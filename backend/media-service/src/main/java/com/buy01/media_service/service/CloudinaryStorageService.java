package com.buy01.media_service.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Iterator;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.buy01.media_service.model.MediaModel;
import com.buy01.media_service.repository.MediaRepository;
import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class CloudinaryStorageService {
    private final Cloudinary cloudinary;
    private final MediaRepository mediaRepository;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final String FOLDER_NAME = "buy01";
    private static final long MAX_PIXELS = 50_000_000;

    @Value("${media.pending-ttl}")
    private Duration pendingTtl;

    public String storeFile(MultipartFile file, String ownerId) {

        // 1. Validate content type
        String contentType = file.getContentType();

        if (contentType == null || !contentType.startsWith("image/")) {
            throw new IllegalArgumentException("Only image files are allowed.");
        }

        // 2. Deep validation
        checkImage(file);

        try {

            String mediId = UUID.randomUUID().toString();

            cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap(
                            "public_id", mediId,
                            "folder", FOLDER_NAME,
                            "tags", "pending",
                            "resource_type", "image",
                            "type", "upload"));

            try {
                mediaRepository.save(new MediaModel(mediId, ownerId, Instant.now().plus(pendingTtl)));
            } catch (RuntimeException e) {
                deleteFile(mediId); // Without a record, nobody could ever use or delete it
                throw e;
            }
            return mediId;
        } catch (Exception e) {

            log.error("Cloudinary upload failed", e);

            throw new RuntimeException(e);

        }
    }

    /** Reads the picture to be sure that it is a real image and not another file with a changed name. */
    private void checkImage(MultipartFile file) {
        try (ImageInputStream input = ImageIO.createImageInputStream(file.getInputStream())) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Invalid image file.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                // A small file can hold a huge picture that would fill the memory
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new IllegalArgumentException("Image dimensions are too large.");
                }
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(8, 8, 0, 0); // Keeps 1 pixel in 64: less memory
                reader.read(0, param);
            } finally {
                reader.dispose();
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (IOException | RuntimeException e) { // Damaged image
            throw new IllegalArgumentException("Invalid image file.", e);
        }
    }

    public Optional<MediaModel> findMedia(String mediaId) {
        return mediaRepository.findById(mediaId);
    }

    public boolean isOwnedBy(String mediaId, String userId) {
        return mediaRepository.findById(mediaId)
                .map(media -> media.getOwnerId().equals(userId))
                .orElse(false);
    }

    public boolean deleteFile(String publicId) {
        try {
            Map result = cloudinary.uploader().destroy(
                    FOLDER_NAME + "/" + publicId,
                    ObjectUtils.asMap(
                            "type", "upload",
                            "resource_type", "image",
                            "invalidate", true)); // Also removes the copies in Cloudinary's cache

            String status = (String) result.get("result");
            boolean ok = "ok".equals(status) || "not found".equals(status);
            if (ok) {
                mediaRepository.deleteById(publicId);
            }
            return ok;
        } catch (Exception e) {
            log.error("Failed to delete image {}", publicId, e);
            return false;
        }
    }

    public record MediaStream(InputStream stream, MediaType contentType, OptionalLong contentLength) {
    }

    public MediaStream getFile(String publicId) {
        // Cloudinary's cache can still hold a deleted image, so our own record decides
        if (!mediaRepository.existsById(publicId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found.");
        }

        String url = cloudinary.url()
                .secure(true)
                .resourceType("image")
                .type("upload")
                .signed(true)
                .generate(FOLDER_NAME + "/" + publicId);

        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() == 404) { // Being deleted right now
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found.");
            }
            if (response.statusCode() != 200) {
                log.error("Cloudinary fetch failed for {} (status {})", publicId, response.statusCode());
                throw new RuntimeException("Failed to fetch image from storage.");
            }

            MediaType type = response.headers()
                    .firstValue("Content-Type")
                    .map(MediaType::parseMediaType)
                    .orElse(MediaType.APPLICATION_OCTET_STREAM);

            OptionalLong length = response.headers().firstValueAsLong("Content-Length");
            return new MediaStream(response.body(), type, length);
        } catch (ResponseStatusException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while fetching image from storage.", e);
        } catch (Exception e) {
            log.error("Cloudinary fetch failed for {}", publicId, e);
            throw new RuntimeException("Failed to fetch image from storage.", e);
        }
    }

    /** The image is now in use: neither MongoDB nor Cloudinary deletes it as an unused upload. */
    public void removePending(String mediaId) {
        MediaModel media = mediaRepository.findById(mediaId).orElse(null);
        if (media == null)
            return;

        mediaRepository.save(new MediaModel(mediaId, media.getOwnerId(), null));

        try {
            cloudinary.uploader().removeTag(
                    "pending",
                    new String[] { FOLDER_NAME + "/" + mediaId },
                    ObjectUtils.asMap(
                            "type", "authenticated",
                            "resource_type", "image"));
        } catch (Exception e) {
            throw new RuntimeException("Failed to remove pending tag.", e);
        }
    }
}