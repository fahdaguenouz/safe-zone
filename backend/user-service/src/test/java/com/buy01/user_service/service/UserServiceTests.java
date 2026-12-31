package com.buy01.user_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.buy01.user_service.dto.RegisterRequest;
import com.buy01.user_service.dto.UpdateProfileRequest;
import com.buy01.user_service.enums.Role;
import com.buy01.user_service.event.UserEventProducer;
import com.buy01.user_service.models.User;
import com.buy01.user_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

class UserServiceTests {

    private final UserRepository users = mock(UserRepository.class);
    private final UserEventProducer events = mock(UserEventProducer.class);
    private final UserService service = new UserService(users, events);
    private final User user = User.builder().id("u1").avatarMediaId("old").build();

    @BeforeEach
    void setUp() {
        when(users.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void changingTheNameKeepsTheAvatar() {
        User saved = service.updateProfile(user, new UpdateProfileRequest("New", "Name", null));

        assertEquals("New", saved.getFirstName());
        assertEquals("old", saved.getAvatarMediaId());
        verifyNoInteractions(events);
    }

    @Test
    void aNewAvatarReplacesAndDeletesTheOldOne() {
        User saved = service.updateProfile(user, new UpdateProfileRequest("A", "B", "new"));

        assertEquals("new", saved.getAvatarMediaId());
        verify(events).publishAvatarAttached("new", "u1");
        verify(events).publishAvatarRemoved("old", "u1");
    }

    @Test
    void whenSavingFailsNoImageIsTouched() {
        when(users.save(any())).thenThrow(new IllegalStateException("database down"));

        assertThrows(IllegalStateException.class,
                () -> service.updateProfile(user, new UpdateProfileRequest("A", "B", "new")));
        verifyNoInteractions(events);
    }

    @Test
    void nobodyCanRegisterAsAdmin() {
        var auth = new AuthService(users, null, null, null);
        var request = new RegisterRequest("A", "B", "admin", "a@b.io", "secret12", Role.ADMIN);
        assertThrows(IllegalArgumentException.class, () -> auth.register(request));
    }

    @Test
    void getUserThrowsWhenNotFound() {
        when(users.findById("missing")).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class, () -> service.getUser("missing"));
    }

    @Test
    void blankAvatarKeepsTheCurrentOne() {
        User saved = service.updateProfile(user, new UpdateProfileRequest("A", "B", "  "));

        assertEquals("old", saved.getAvatarMediaId());
        verifyNoInteractions(events);
    }

    @Test
    void firstAvatarDoesNotTriggerRemoval() {
        User noAvatar = User.builder().id("u2").avatarMediaId(null).build();
        User saved = service.updateProfile(noAvatar, new UpdateProfileRequest("A", "B", "first"));

        assertEquals("first", saved.getAvatarMediaId());
        verify(events).publishAvatarAttached("first", "u2");
    }

    @Test
    void duplicateEmailIsRefused() {
        when(users.existsByEmail("taken@test.io")).thenReturn(true);
        var auth = new AuthService(users, null, null, null);
        var request = new RegisterRequest("A", "B", "user1", "taken@test.io", "secret12", Role.CLIENT);
        assertThrows(IllegalArgumentException.class, () -> auth.register(request));
    }

    @Test
    void duplicateUsernameIsRefused() {
        when(users.existsByUsername("taken")).thenReturn(true);
        var auth = new AuthService(users, null, null, null);
        var request = new RegisterRequest("A", "B", "taken", "new@test.io", "secret12", Role.CLIENT);
        assertThrows(IllegalArgumentException.class, () -> auth.register(request));
    }
}
