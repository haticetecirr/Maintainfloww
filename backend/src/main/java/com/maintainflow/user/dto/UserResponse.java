package com.maintainflow.user.dto;

import com.maintainflow.user.Role;
import com.maintainflow.user.Specialty;
import com.maintainflow.user.User;

/**
 * User data returned by the API. The password hash is never included (SDD Section 2.2).
 */
public record UserResponse(Long id, String username, String fullName, Role role, Specialty specialty,
                           boolean active) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getRole(),
                user.getSpecialty(), user.isActive());
    }
}
