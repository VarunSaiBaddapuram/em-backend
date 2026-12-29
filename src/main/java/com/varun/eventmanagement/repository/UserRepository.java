package com.varun.eventmanagement.repository;

import com.varun.eventmanagement.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Spring Data JPA repository for User entities.
 *
 * Spring automatically generates SQL implementations for all method signatures
 * that follow the naming convention (findBy*, existsBy*, etc.).
 * No SQL queries need to be written manually for these operations.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Finds a user by their email address.
     * Used by:
     *  - UserDetailsServiceImpl: to load user for Spring Security authentication.
     *  - AuthService.login(): to verify credentials.
     *
     * Returns Optional.empty() if no user with that email exists.
     */
    Optional<User> findByEmail(String email); 

    /**
     * Checks whether an email is already registered.
     * Used by AuthService.register() to detect duplicates before attempting
     * to save, giving a clear 409 Conflict response instead of a DB constraint error.
     */
    boolean existsByEmail(String email);
}
