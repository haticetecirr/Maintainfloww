package com.maintainflow.user.dto;

import com.maintainflow.user.Role;
import com.maintainflow.user.Specialty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of PUT /api/users/{uid} (FR-2). The username cannot be changed because it identifies
 * the person in all records.
 */
public record UpdateUserRequest(
        @NotBlank
        @Size(min = 2, max = 100)
        String fullName,

        @NotNull
        Role role,

        Specialty specialty) {
}
