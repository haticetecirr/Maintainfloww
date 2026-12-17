package com.maintainflow.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.maintainflow.user.Role;
import com.maintainflow.user.User;

/**
 * Unit tests of token creation and validation (NFR-2).
 */
class JwtServiceTest {

    private static final String SECRET = "test-secret-that-is-at-least-32-characters";

    private static User user() {
        User user = new User("ayse", "hash", "Ayşe", Role.SUPERVISOR, null);
        ReflectionTestUtils.setField(user, "id", 42L);
        return user;
    }

    @Test
    void tokenContainsUserIdAndExpiresAfterEightHours() {  // TC-NFR-2-3
        JwtService service = new JwtService(SECRET, 8);

        JwtService.IssuedToken issued = service.generateToken(user());

        assertThat(service.extractUserId(issued.token())).contains(42L);
        Duration validity = Duration.between(Instant.now(), issued.expiresAt());
        assertThat(validity).isBetween(Duration.ofHours(8).minusMinutes(1), Duration.ofHours(8));
    }

    @Test
    void expiredTokenIsRejected() {  // TC-NFR-2-4
        JwtService service = new JwtService(SECRET, 0);

        String token = service.generateToken(user()).token();

        assertThat(service.extractUserId(token)).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {  // TC-NFR-2-5
        String token = new JwtService("another-secret-that-is-at-least-32-chars", 8).generateToken(user()).token();

        assertThat(new JwtService(SECRET, 8).extractUserId(token)).isEmpty();
    }

    @Test
    void tamperedOrGarbageTokenIsRejected() {  // TC-NFR-2-6
        JwtService service = new JwtService(SECRET, 8);
        String token = service.generateToken(user()).token();
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");

        assertThat(service.extractUserId(tampered)).isEmpty();
        assertThat(service.extractUserId("garbage")).isEmpty();
    }

    @Test
    void shortSecretIsRefusedAtStartUp() {  // TC-NFR-2-7
        assertThatThrownBy(() -> new JwtService("too-short", 8)).isInstanceOf(IllegalStateException.class);
    }
}
