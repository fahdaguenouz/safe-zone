package com.buy01.media_service.controllers;

import java.util.ArrayList;
import java.time.Duration;
import java.util.List;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import com.buy01.media_service.model.MediaModel;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.buy01.media_service.service.CloudinaryStorageService;
import com.buy01.media_service.service.CloudinaryStorageService.MediaStream;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/media")
@RequiredArgsConstructor
public class MediaController {

    private final CloudinaryStorageService storageService;

    @PostMapping("/upload")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<String>> uploadFiles(
            @RequestParam("file") List<MultipartFile> files,
            @AuthenticationPrincipal String userId
    //
    ) {
        List<String> mediaIDs = new ArrayList<>();
        for (MultipartFile file : files) {
            String mediaPublicId = storageService.storeFile(file, userId);
            mediaIDs.add(mediaPublicId);
        }
        return ResponseEntity.ok(mediaIDs);
    }

    @DeleteMapping("/{publicId}")
    public ResponseEntity<String> deleteImage(
            @PathVariable String publicId,
            @AuthenticationPrincipal String userId) {

        MediaModel media = storageService.findMedia(publicId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found."));
        if (!media.getOwnerId().equals(userId)) {
            throw new AccessDeniedException("Only the owner can delete this image.");
        }
        if (media.isInUse()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This image is in use. Remove it from the product or profile first.");
        }

        boolean deleted = storageService.deleteFile(publicId);

        if (deleted) {
            return ResponseEntity.ok("Image deleted successfully.");
        }

        return ResponseEntity.badRequest()
                .body("Failed to delete image.");
    }

    @GetMapping("/{publicId}")
    public ResponseEntity<InputStreamResource> get(@PathVariable String publicId) {
        MediaStream media = storageService.getFile(publicId);

        BodyBuilder response = ResponseEntity.ok()
                .contentType(media.contentType())
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate());
        media.contentLength().ifPresent(length -> response.contentLength(length));

        return response.body(new InputStreamResource(media.stream()));
    }
}