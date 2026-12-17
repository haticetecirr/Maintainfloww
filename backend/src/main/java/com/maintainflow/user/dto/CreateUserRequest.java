package com.maintainflow.user.dto;

import com.maintainflow.user.Role;
import com.maintainflow.user.Specialty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/users (FR-2). Specialty is required only for technicians;
 * the service checks that rule.
 */
public record CreateUserRequest(
        @NotBlank
        @Size(min = 3, max = 50)
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "may contain only letters, digits, '.', '_' and '-'")
        String username,

        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @NotBlank
        @Size(min = 2, max = 100)
        String fullName,

        @NotNull
        Role role,

        Specialty specialty) {
}
