package com.buy01.media_service.config;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class CloudinaryPendingTTL {
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Value("${media.pending-ttl}")
    private Duration pendingTtl;

    @Value("${cloudinary.ttl-webhook-url}")
    private String webhookUrl;

    @EventListener(ApplicationReadyEvent.class)
    public void publish() {
        String body = "{\"pending-ttl\":%d}".formatted(pendingTtl.toSeconds());
        HttpRequest request = HttpRequest.newBuilder(URI.create(webhookUrl))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .whenComplete((response, error) -> {
                    if (error != null) {
                        log.error("Failed to send pending TTL", error);
                    } else if (response.statusCode() >= 300) {
                        log.error("TTL webhook returned {}", response.statusCode());
                    }
                });
    }
}