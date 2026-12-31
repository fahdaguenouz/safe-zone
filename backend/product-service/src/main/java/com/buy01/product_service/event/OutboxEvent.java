package com.buy01.product_service.event;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** A Kafka message waiting to be sent. The key is the ID of the user who acted. */
@Document("outbox")
public record OutboxEvent(@Id String id, String topic, String key, String payload, Instant createdAt) {
}
