package com.buy01.user_service.controller;

import com.buy01.user_service.dto.UpdateProfileRequest;
import com.buy01.user_service.dto.UserProfileResponse;
import com.buy01.user_service.models.User;
import com.buy01.user_service.enums.Role;
import com.buy01.user_service.dto.PublicUserResponse;
import com.buy01.user_service.service.UserService;
import org.springframework.security.access.AccessDeniedException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    // GET /users/me - Fetch my own profile
    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getCurrentProfile(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(mapToResponse(currentUser));
    }

    // PUT /users/me - Update my own profile
    @PutMapping("/me")
    public ResponseEntity<UserProfileResponse> updateProfile(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody UpdateProfileRequest request) {

        return ResponseEntity.ok(mapToResponse(userService.updateProfile(currentUser, request)));
    }

    // Helper method to convert the User entity to a safe DTO
    private UserProfileResponse mapToResponse(User user) {

        return UserProfileResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .username(user.getUsername())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole())
                .avatarMediaId(user.getAvatarMediaId())
                .createdAt(user.getCreatedAt())
                .build();
    }

    // Contains the email, so only for the user and admins
    @GetMapping("/{userId}")
    public ResponseEntity<UserProfileResponse> getUserById(
            @PathVariable String userId,
            @AuthenticationPrincipal User currentUser) {
        if (!currentUser.getId().equals(userId) && currentUser.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("This profile belongs to another user.");
        }
        return ResponseEntity.ok(mapToResponse(userService.getUser(userId)));
    }

    // Public: what guests see about a seller
    @GetMapping("/{userId}/public")
    public ResponseEntity<PublicUserResponse> getPublicProfile(@PathVariable String userId) {
        User user = userService.getUser(userId);
        return ResponseEntity.ok(
                new PublicUserResponse(user.getId(), user.getUsername(), user.getAvatarMediaId()));
    }
}
