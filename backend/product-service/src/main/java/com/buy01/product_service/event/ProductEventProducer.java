package com.buy01.product_service.event;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProductEventProducer {

    private static final String DELETION_TOPIC = "product-deletion-topic";
    private static final String ATTACHED_TOPIC = "product-media-attached-topic";

    private final Outbox outbox;

    /** The image is no longer used by any product: Media Service deletes it. */
    public void publishImageRemoved(String mediaId, String sellerId) {
        outbox.add(DELETION_TOPIC, sellerId, mediaId);
    }

    public void publishImageAttached(String mediaId, String sellerId) {
        outbox.add(ATTACHED_TOPIC, sellerId, mediaId);
    }
}
