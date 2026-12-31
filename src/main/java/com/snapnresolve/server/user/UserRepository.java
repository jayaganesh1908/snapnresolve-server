package com.snapnresolve.server.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Reads and saves rows in the "users" table.
 * Spring writes the SQL for these methods from their names.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
