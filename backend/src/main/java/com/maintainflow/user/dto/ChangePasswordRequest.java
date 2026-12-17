package com.maintainflow.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of PUT /api/users/{uid}/password: the supervisor sets or resets a password (FR-2).
 * BCrypt uses at most 72 bytes, so longer passwords are refused.
 */
public record ChangePasswordRequest(
        @NotBlank
        @Size(min = 8, max = 72)
        String newPassword) {
}
