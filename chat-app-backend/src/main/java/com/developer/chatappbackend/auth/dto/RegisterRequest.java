package com.developer.chatappbackend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

        @NotBlank @Email @Size(max = 254)
        String email,

        @NotBlank
        @Pattern(regexp = "^[a-z0-9_]{3,32}$",
                message = "username must be 3-32 chars of lowercase letters, digits or underscore")
        String username,

        @NotBlank @Size(min = 1, max = 80)
        String displayName,

        @NotBlank
        @Size(min = 8, max = 72, message = "password must be 8-72 characters")
        @Pattern(regexp = ".*[A-Za-z].*", message = "password must contain a letter")
        @Pattern(regexp = ".*\\d.*", message = "password must contain a digit")
        String password
) {}
