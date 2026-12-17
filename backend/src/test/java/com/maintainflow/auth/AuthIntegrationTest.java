package com.maintainflow.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.maintainflow.support.IntegrationTest;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;

/**
 * FR-1, FR-2, NFR-2, NFR-3: login, token checks and deactivated users, through the real API.
 */
class AuthIntegrationTest extends IntegrationTest {

    @Test
    void loginWithCorrectCredentialsReturnsTokenAndUser() throws Exception {  // TC-FR-1-1
        User user = createUser(Role.OPERATOR, "Secret123");

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", user.getUsername(), "password", "Secret123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.username").value(user.getUsername()))
                .andExpect(jsonPath("$.user.role").value("OPERATOR"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void usernameIsCaseInsensitive() throws Exception {  // TC-FR-1-2
        User user = createUser(Role.OPERATOR, "Secret123");

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", user.getUsername().toUpperCase(), "password", "Secret123"))))
                .andExpect(status().isOk());
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {  // TC-FR-1-3
        User user = createUser(Role.OPERATOR, "Secret123");

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", user.getUsername(), "password", "wrong-pass"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void loginWithUnknownUserReturns401() throws Exception {  // TC-FR-1-4
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "nobody", "password", "Secret123"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void loginWithEmptyFieldsReturns400WithFieldErrors() throws Exception {  // TC-NFR-4-1
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "", "password", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
    }

    @Test
    void malformedJsonReturns400() throws Exception {  // TC-NFR-4-2
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void deactivatedUserCannotLogIn() throws Exception {  // TC-FR-2-1
        User user = createUser(Role.OPERATOR, "Secret123");
        user.deactivate();
        userRepository.save(user);

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", user.getUsername(), "password", "Secret123"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deactivatedUserIsRejectedEvenWithAValidToken() throws Exception {  // TC-FR-2-2
        User supervisor = createUser(Role.SUPERVISOR);
        String token = bearer(supervisor);
        supervisor.deactivate();
        userRepository.save(supervisor);

        mockMvc.perform(get("/api/users").header("Authorization", token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void requestWithoutTokenReturns401() throws Exception {  // TC-NFR-2-1
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void requestWithInvalidTokenReturns401() throws Exception {  // TC-NFR-2-2
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer not.a.valid.token"))
                .andExpect(status().isUnauthorized());
    }
}
