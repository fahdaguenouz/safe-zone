package com.buy01.user_service.dto;

import com.buy01.user_service.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank(message = "First name is required") @Size(max = 50, message = "First name cannot be longer than 50 characters") String firstName,
    @NotBlank(message = "Last name is required") @Size(max = 50, message = "Last name cannot be longer than 50 characters") String lastName,
    @NotBlank(message = "Username is required") @Size(min = 3, max = 20, message = "Username must be between 3 and 20 characters") @Pattern(regexp = "[^@]*", message = "Username cannot contain @") String username,
    @NotBlank(message = "Email is required") @Email(message = "Invalid email format") String email,
    @NotBlank(message = "Password is required") @Size(min = 6, message = "Password must be at least 6 characters") String password,
    @NotNull(message = "Role is required") Role role
) {}