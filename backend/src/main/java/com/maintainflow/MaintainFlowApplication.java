package com.maintainflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/**
 * Entry point of the MaintainFlow REST API.
 * Spring's default in-memory user is disabled because users log in with JWT (see SecurityConfig).
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class MaintainFlowApplication {

    public static void main(String[] args) {
        SpringApplication.run(MaintainFlowApplication.class, args);
    }
}
