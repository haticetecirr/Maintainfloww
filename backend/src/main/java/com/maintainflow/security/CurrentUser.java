package com.maintainflow.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.maintainflow.common.exception.UnauthorizedException;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.user.UserRepository;

/**
 * Gives services access to the logged-in user, for example for ownership checks
 * ("only the assigned technician may start") and for recording who made a change.
 */
@Component
public class CurrentUser {

    private final UserRepository userRepository;

    public CurrentUser(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** The principal of the current request. */
    public AuthenticatedUser principal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new UnauthorizedException("Not authenticated");
        }
        return user;
    }

    public Long id() {
        return principal().id();
    }

    public boolean hasRole(Role role) {
        return principal().role() == role;
    }

    /** Loads the current user as a managed entity, for relations such as reporter or author. */
    public User get() {
        return userRepository.findById(id())
                .orElseThrow(() -> new UnauthorizedException("Not authenticated"));
    }
}
