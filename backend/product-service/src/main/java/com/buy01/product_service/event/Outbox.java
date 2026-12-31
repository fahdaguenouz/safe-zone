package com.buy01.product_service.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Saves Kafka messages in MongoDB and sends them in the background. If Kafka is down, the user's
 * request still works and the message is sent later. A message can be sent twice, never lost.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class Outbox {

    private final OutboxRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public void add(String topic, String key, String payload) {
        repository.save(new OutboxEvent(UUID.randomUUID().toString(), topic, key, payload, Instant.now()));
    }

    @Scheduled(fixedDelay = 1000)
    public void sendWaiting() {
        for (OutboxEvent event : repository.findTop100ByOrderByCreatedAtAsc()) {
            try {
                kafkaTemplate.send(event.topic(), event.key(), event.payload()).get(15, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.warn("Kafka is not available, will try again: {}", e.getMessage());
                return;
            }
            repository.deleteById(event.id());
        }
    }
}
