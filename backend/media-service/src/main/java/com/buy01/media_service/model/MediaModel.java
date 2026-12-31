package com.buy01.media_service.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Document("media")
@Getter
@AllArgsConstructor
public class MediaModel {
    @Id
    private String id;

    private String ownerId;

    /** MongoDB deletes the record at this time. Null once the image is in use. */
    @Indexed(expireAfterSeconds = 0)
    private Instant expiresAt;

    public boolean isInUse() {
        return expiresAt == null;
    }
}
