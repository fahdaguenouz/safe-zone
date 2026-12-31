package com.buy01.product_service.event;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface OutboxRepository extends MongoRepository<OutboxEvent, String> {
    List<OutboxEvent> findTop100ByOrderByCreatedAtAsc();
}
