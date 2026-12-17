package com.maintainflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.maintainflow.auth.dto.LoginRequest;
import com.maintainflow.auth.dto.LoginResponse;
import com.maintainflow.common.exception.UnauthorizedException;
import com.maintainflow.security.JwtService;
import com.maintainflow.security.JwtService.IssuedToken;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.user.UserRepository;

/**
 * Unit tests of login (FR-1, FR-2, NFR-1).
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtService jwtService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    private User operator() {
        return new User("ayse", passwordEncoder.encode("Secret123"), "Ayşe", Role.OPERATOR, null);
    }

    @Test
    void correctPasswordReturnsToken() {  // TC-FR-1-6
        User user = operator();
        when(userRepository.findByUsername("ayse")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn(new IssuedToken("jwt", Instant.now()));

        LoginResponse response = service.login(new LoginRequest("Ayse", "Secret123"));

        assertThat(response.token()).isEqualTo("jwt");
        assertThat(response.user().username()).isEqualTo("ayse");
    }

    @Test
    void wrongPasswordIsRejected() {  // TC-FR-1-7
        when(userRepository.findByUsername("ayse")).thenReturn(Optional.of(operator()));

        assertThatThrownBy(() -> service.login(new LoginRequest("ayse", "wrong")))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void unknownUserGetsTheSameMessage() {  // TC-FR-1-8
        when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody", "Secret123")))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
    }

    @Test
    void deactivatedUserIsRejected() {  // TC-FR-2-23
        User user = operator();
        user.deactivate();
        when(userRepository.findByUsername("ayse")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.login(new LoginRequest("ayse", "Secret123")))
                .isInstanceOf(UnauthorizedException.class);
    }
}
