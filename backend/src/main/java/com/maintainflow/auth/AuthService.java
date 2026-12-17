package com.maintainflow.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.auth.dto.LoginRequest;
import com.maintainflow.auth.dto.LoginResponse;
import com.maintainflow.common.exception.UnauthorizedException;
import com.maintainflow.security.JwtService;
import com.maintainflow.security.JwtService.IssuedToken;
import com.maintainflow.user.User;
import com.maintainflow.user.UserRepository;
import com.maintainflow.user.UserService;
import com.maintainflow.user.dto.UserResponse;

/**
 * Login with a personal username and password (FR-1).
 * The same message is returned for an unknown user, a wrong password and a deactivated
 * account, so the answer does not reveal which usernames exist.
 */
@Service
public class AuthService {

    static final String INVALID_CREDENTIALS = "Invalid username or password";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String username = UserService.normalizeUsername(request.username());
        User user = userRepository.findByUsername(username)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .filter(User::isActive)
                .orElseThrow(() -> new UnauthorizedException(INVALID_CREDENTIALS));
        IssuedToken token = jwtService.generateToken(user);
        return new LoginResponse(token.token(), token.expiresAt(), UserResponse.from(user));
    }
}
