package com.varun.eventmanagement.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Request body for POST /api/auth/register.
 *
 * Password policy (enforced by @Pattern):
 *   - At least 8 characters
 *   - At least one uppercase letter  (A-Z)
 *   - At least one lowercase letter  (a-z)
 *   - At least one digit             (0-9)
 *   - At least one special character (@$!%*?&)
 *
 * The role field is intentionally absent — clients cannot choose their role.
 * All self-registered users receive ROLE_USER automatically in AuthService.
 * ADMIN accounts are created only through the seeded DataLoader.
 */
@Data
public class RegisterRequest {

    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters")
    private String name;

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid address (e.g. user@example.com)")
    private String email;

    /**
     * Password policy:
     * (?=.*[a-z])   — at least one lowercase letter
     * (?=.*[A-Z])   — at least one uppercase letter
     * (?=.*\d)      — at least one digit
     * (?=.*[@$!%*?&]) — at least one special character
     * .{8,}         — minimum 8 characters total
     */
    @NotBlank(message = "Password is required")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$",
        message = "Password must be at least 8 characters and include uppercase, "
                + "lowercase, a digit, and a special character (@$!%*?&)"
    )
    private String password;
}
