package com.maintainflow.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for users. Spring Data generates parameterized queries (NFR-4).
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    List<User> findAllByOrderByFullNameAsc();

    List<User> findByRoleAndActiveTrueOrderByFullNameAsc(Role role);
}
