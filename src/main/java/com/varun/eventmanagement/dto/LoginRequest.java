package com.varun.eventmanagement.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Request body for POST /api/auth/login.
 *
 * Intentionally minimal — only email and password.
 * Spring Security's AuthenticationManager handles credential verification.
 *
 * Note: we deliberately do NOT enforce the same password-complexity @Pattern
 * here as in RegisterRequest. That would break logins for any user whose
 * password was created under a different policy, and it leaks information
 * about the password rules to attackers via validation error messages.
 */
@Data
public class LoginRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid address")
    private String email;

    @NotBlank(message = "Password is required")
    private String password;
}
