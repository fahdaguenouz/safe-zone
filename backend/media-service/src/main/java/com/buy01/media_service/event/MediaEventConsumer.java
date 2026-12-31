package com.buy01.media_service.event;

import com.buy01.media_service.service.CloudinaryStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

// Message value = media ID, message key = ID of the user who acted.
// Media IDs are public, so ownership is checked before touching an image.
@Service
@RequiredArgsConstructor
@Slf4j
public class MediaEventConsumer {

    private final CloudinaryStorageService cloudinaryStorageService;

    @KafkaListener(topics = "product-deletion-topic", groupId = "media-group")
    public void consumeProductDeletedEvent(
            @Payload String publicId,
            @Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String userId) {

        log.info("Received delete event for image: {}", publicId);

        if (!cloudinaryStorageService.isOwnedBy(publicId, userId)) {
            log.warn("Ignored delete event: user {} does not own image {}", userId, publicId);
            return;
        }

        // Failing here makes Kafka deliver the message again (see KafkaErrorConfig)
        if (!cloudinaryStorageService.deleteFile(publicId)) {
            throw new IllegalStateException("Could not delete image " + publicId);
        }
        log.info("Deleted image {} from Cloudinary", publicId);
    }

    // The image is now used by a product or an avatar, so it must not expire
    @KafkaListener(topics = "product-media-attached-topic", groupId = "media-group")
    public void consumeMediaAttachedEvent(
            @Payload String mediaId,
            @Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String userId) {

        if (!cloudinaryStorageService.isOwnedBy(mediaId, userId)) {
            log.warn("Ignored attach event: user {} does not own image {}", userId, mediaId);
            return;
        }
        cloudinaryStorageService.removePending(mediaId);
    }
}
