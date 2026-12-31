package com.buy01.user_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
    @NotBlank(message = "First name is required") @Size(max = 50, message = "First name cannot be longer than 50 characters") String firstName,
    @NotBlank(message = "Last name is required") @Size(max = 50, message = "Last name cannot be longer than 50 characters") String lastName,
    String avatarMediaId 
) {}