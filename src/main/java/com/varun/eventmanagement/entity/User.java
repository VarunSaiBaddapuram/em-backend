package com.varun.eventmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Represents an application user.
 *
 * Implements Spring Security's UserDetails so Spring can use this entity
 * directly for authentication without a separate adapter class.
 *
 * Design decisions:
 * - We use @Getter/@Setter instead of @Data to avoid Lombok generating
 *   equals()/hashCode() based on all fields (including password), which
 *   would be a security and correctness risk for a JPA entity.
 * - The password field is never returned in API responses; use UserResponse DTO.
 * - The role is stored as a STRING (EnumType.STRING) so adding new roles
 *   in future does not break existing database rows.
 * - email is the "username" for Spring Security — it is unique and is used
 *   as the subject claim in JWT tokens.
 */
@Entity
@Table(
        name = "users",
        uniqueConstraints = @UniqueConstraint(name = "uk_users_email", columnNames = "email")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Full display name of the user. Cannot be blank. */
    @Column(nullable = false)
    private String name;

    /**
     * Email address used as the login identifier.
     * Must be unique across all users (enforced at both DB and service level).
     */
    @Column(nullable = false, unique = true, length = 255)
    private String email;

    /**
     * BCrypt-hashed password. Raw passwords are NEVER stored.
     * This field must NEVER appear in any API response or DTO.
     */
    @Column(nullable = false)
    private String password;

    /**
     * The user's role. Controls which API endpoints they can access.
     * ADMIN accounts are never created through public registration — they are
     * seeded by the application's DataLoader on startup.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /** Audit timestamp — set once when the record is first persisted. */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // -------------------------------------------------------------------------
    // UserDetails contract — required by Spring Security
    // -------------------------------------------------------------------------

    /**
     * Returns the granted authority for this user.
     * Spring Security expects roles to be prefixed with "ROLE_".
     * Example: Role.ADMIN → GrantedAuthority("ROLE_ADMIN")
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    /**
     * Spring Security uses email as the unique username identifier.
     * This is also what gets stored as the subject in the JWT token.
     */
    @Override
    public String getUsername() {
        return email;
    }

    /** Account expiry — always active in this application. */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /** Account lock status — not implemented; always unlocked. */
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    /** Credential expiry — JWT handles session lifetime; always non-expired here. */
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /** Soft-delete / disable flag — not implemented; always enabled. */
    @Override
    public boolean isEnabled() {
        return true;
    }

    /**
     * Safe toString that deliberately OMITS the password field.
     * This prevents passwords from appearing in application logs.
     */
    @Override
    public String toString() {
        return "User{id=" + id + ", name='" + name + "', email='" + email
                + "', role=" + role + ", createdAt=" + createdAt + "}";
    }
}
