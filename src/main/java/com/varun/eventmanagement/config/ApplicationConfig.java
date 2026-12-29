package com.varun.eventmanagement.config;

import com.varun.eventmanagement.service.UserDetailsServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Defines the core Spring Security beans required for authentication.
 *
 * Separated from SecurityConfig to keep each class focused:
 *  - ApplicationConfig  → WHAT to use (beans: encoder, provider, manager)
 *  - SecurityConfig     → HOW to use them (rules: which URLs need auth, filters)
 *
 * Beans defined here:
 *
 * 1. PasswordEncoder (BCrypt)
 *    BCrypt is a password-hashing function designed to be slow to crack.
 *    Default strength factor is 10 (2^10 = 1024 rounds).
 *    Every call to encode() produces a different salt+hash even for the same input.
 *
 * 2. AuthenticationProvider (DaoAuthenticationProvider)
 *    Teaches Spring Security how to verify a username+password combination:
 *      a. Load the UserDetails by username (email) from UserDetailsServiceImpl.
 *      b. Compare the raw password with the stored BCrypt hash using PasswordEncoder.
 *
 * 3. AuthenticationManager
 *    The entry point for programmatic authentication (used in AuthService.login).
 *    Retrieved from AuthenticationConfiguration which Spring auto-configures.
 */
@Configuration
@RequiredArgsConstructor
public class ApplicationConfig {

    private final UserDetailsServiceImpl userDetailsService;

    /**
     * BCrypt password encoder.
     * Used for hashing passwords on registration and verifying them on login.
     * NEVER use plain-text or MD5/SHA-1 encoders in production.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * DAO-based authentication provider.
     * Wires together our UserDetailsService and PasswordEncoder so Spring
     * Security knows how to authenticate a username/password login attempt.
     */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    /**
     * Exposes the AuthenticationManager as a Spring bean.
     * AuthenticationManager.authenticate() is called in AuthService.login()
     * to validate credentials programmatically.
     *
     * AuthenticationConfiguration is auto-configured by Spring Boot and
     * provides the manager that uses our authenticationProvider() above.
     */
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
