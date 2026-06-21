package com.developer.chatappbackend.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** All fields optional (PATCH semantics); null means "leave unchanged". */
public record UpdateProfileRequest(

        @Size(min = 1, max = 80)
        String displayName,

        @Pattern(regexp = "^[a-z0-9_]{3,32}$",
                message = "username must be 3-32 chars of lowercase letters, digits or underscore")
        String username
) {}
