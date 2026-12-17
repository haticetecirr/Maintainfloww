package com.maintainflow.auth.dto;

import java.time.Instant;

import com.maintainflow.user.dto.UserResponse;

/**
 * The JWT, when it expires, and the logged-in user's data (FR-1, NFR-2).
 */
public record LoginResponse(String token, Instant expiresAt, UserResponse user) {
}
