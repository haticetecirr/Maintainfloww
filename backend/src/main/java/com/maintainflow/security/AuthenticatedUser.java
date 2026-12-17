package com.maintainflow.security;

import com.maintainflow.user.Role;

/**
 * The logged-in user as stored in the security context for one request.
 * It is built from the database on every request, so role changes and
 * deactivation take effect immediately.
 */
public record AuthenticatedUser(Long id, String username, String fullName, Role role) {
}
