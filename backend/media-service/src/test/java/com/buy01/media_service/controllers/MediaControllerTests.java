package com.buy01.media_service.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.buy01.media_service.event.MediaEventConsumer;
import com.buy01.media_service.model.MediaModel;
import com.buy01.media_service.service.CloudinaryStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

class MediaControllerTests {

    private final CloudinaryStorageService storage = mock(CloudinaryStorageService.class);
    private final MediaController controller = new MediaController(storage);

    @BeforeEach
    void setUp() {
        when(storage.findMedia(any())).thenReturn(Optional.empty());
        when(storage.findMedia("free"))
                .thenReturn(Optional.of(new MediaModel("free", "owner", Instant.now())));
        when(storage.findMedia("used"))
                .thenReturn(Optional.of(new MediaModel("used", "owner", null)));
    }

    @Test
    void ownerDeletesAnUnusedImage() {
        when(storage.deleteFile("free")).thenReturn(true);
        assertEquals(200, controller.deleteImage("free", "owner").getStatusCode().value());
    }

    @Test
    void otherDeletionsAreRefused() {
        assertThrows(AccessDeniedException.class, () -> controller.deleteImage("free", "other"));
        assertStatus(409, "used");
        assertStatus(404, "missing");
        verify(storage, never()).deleteFile(any());
    }

    @Test
    void kafkaEventsOnlyWorkForTheOwner() {
        when(storage.isOwnedBy("free", "owner")).thenReturn(true);
        when(storage.deleteFile("free")).thenReturn(true);
        var consumer = new MediaEventConsumer(storage);

        for (String user : new String[] { "other", null }) {
            consumer.consumeProductDeletedEvent("free", user);
            consumer.consumeMediaAttachedEvent("free", user);
        }
        verify(storage, never()).deleteFile(any());
        verify(storage, never()).removePending(any());

        consumer.consumeProductDeletedEvent("free", "owner");
        consumer.consumeMediaAttachedEvent("free", "owner");
        verify(storage).deleteFile("free");
        verify(storage).removePending("free");
    }

    @Test
    void aFailedDeletionIsReportedSoKafkaTriesAgain() {
        when(storage.isOwnedBy("free", "owner")).thenReturn(true);
        when(storage.deleteFile("free")).thenReturn(false);
        var consumer = new MediaEventConsumer(storage);
        assertThrows(IllegalStateException.class, () -> consumer.consumeProductDeletedEvent("free", "owner"));
    }

    @Test
    void kafkaAttachEventRemovesPending() {
        when(storage.isOwnedBy("free", "owner")).thenReturn(true);
        var consumer = new MediaEventConsumer(storage);
        consumer.consumeMediaAttachedEvent("free", "owner");
        verify(storage).removePending("free");
    }

    private void assertStatus(int status, String id) {
        var error = assertThrows(ResponseStatusException.class, () -> controller.deleteImage(id, "owner"));
        assertEquals(status, error.getStatusCode().value());
    }
}
