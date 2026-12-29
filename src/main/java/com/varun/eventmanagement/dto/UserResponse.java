package com.varun.eventmanagement.dto;

/**
 * Safe user information returned in API responses.
 * Contains no password or sensitive credential data.
 *
 * Returned alongside the JWT token in AuthResponse,
 * so the client immediately knows the logged-in user's name, email, and role
 * without needing to make a separate "get profile" request.
 */
public class UserResponse {

    private Long id;
    private String name;
    private String email;
    private String role; // "USER" or "ADMIN" as a plain string for clarity

    public UserResponse(Long id, String name, String email, String role) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.role = role;
    }

    public Long getId()      { return id; }
    public String getName()  { return name; }
    public String getEmail() { return email; }
    public String getRole()  { return role; }
}
