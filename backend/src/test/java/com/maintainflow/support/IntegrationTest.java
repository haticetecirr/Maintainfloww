package com.maintainflow.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.maintainflow.security.JwtService;
import com.maintainflow.user.Role;
import com.maintainflow.user.Specialty;
import com.maintainflow.user.User;
import com.maintainflow.user.UserRepository;

/**
 * Base class of integration tests: the full application with MockMvc against a real
 * PostgreSQL database started in Docker by Testcontainers (SDD Section 8.2).
 * One container is shared by all test classes to keep the test run fast.
 * Demo data is not loaded, so each test creates exactly the users it needs. The daily planned
 * maintenance job is turned off; tests call its service methods directly.
 */
@SpringBootTest(properties = {"app.seed.enabled=false", "app.scheduler.enabled=false"})
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @Autowired
    protected JwtService jwtService;

    private static int counter;

    /** Saves a user with a unique username and the given password. */
    protected User createUser(Role role, String password) {
        counter++;
        Specialty specialty = role == Role.TECHNICIAN ? Specialty.MECHANICAL : null;
        String username = role.name().toLowerCase() + "_" + System.nanoTime() + "_" + counter;
        return userRepository.save(new User(username, passwordEncoder.encode(password),
                "Test " + role.name(), role, specialty));
    }

    protected User createUser(Role role) {
        return createUser(role, "Password1");
    }

    /** "Bearer <jwt>" header value for the given user. */
    protected String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user).token();
    }

    protected String json(Object body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }
}
