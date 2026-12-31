package com.buy01.user_service.event;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserEventProducer {

    // Media Service handles avatars and product images in the same way
    private static final String ATTACHED_TOPIC = "product-media-attached-topic";
    private static final String DELETION_TOPIC = "product-deletion-topic";

    private final Outbox outbox;

    public void publishAvatarAttached(String mediaId, String userId) {
        outbox.add(ATTACHED_TOPIC, userId, mediaId);
    }

    public void publishAvatarRemoved(String mediaId, String userId) {
        outbox.add(DELETION_TOPIC, userId, mediaId);
    }
}
