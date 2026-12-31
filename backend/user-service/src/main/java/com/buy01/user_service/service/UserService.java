package com.buy01.user_service.service;

import com.buy01.user_service.dto.UpdateProfileRequest;
import com.buy01.user_service.event.UserEventProducer;
import com.buy01.user_service.models.User;
import com.buy01.user_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserEventProducer eventProducer;

    public User getUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }

    public User updateProfile(User user, UpdateProfileRequest request) {
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());

        String oldAvatar = user.getAvatarMediaId();
        String newAvatar = request.avatarMediaId();
        // Without a new avatar, keep the current one
        if (newAvatar == null || newAvatar.isBlank() || newAvatar.equals(oldAvatar)) {
            return userRepository.save(user);
        }

        user.setAvatarMediaId(newAvatar);
        User saved = userRepository.save(user);

        eventProducer.publishAvatarAttached(newAvatar, user.getId());
        if (oldAvatar != null) {
            eventProducer.publishAvatarRemoved(oldAvatar, user.getId());
        }
        return saved;
    }
}
