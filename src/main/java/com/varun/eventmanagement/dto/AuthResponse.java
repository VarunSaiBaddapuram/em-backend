package com.varun.eventmanagement.dto;

/**
 * Response body returned by both /api/auth/register and /api/auth/login.
 *
 * Includes:
 *  - token     : the signed JWT to be sent in subsequent requests via
 *                Authorization: Bearer <token>
 *  - tokenType : always "Bearer" (standard OAuth2/JWT convention)
 *  - user      : safe user info (id, name, email, role) — no password
 *
 * Example JSON:
 * {
 *   "token": "eyJhbGciOiJIUzI1NiJ9...",
 *   "tokenType": "Bearer",
 *   "user": {
 *     "id": 1,
 *     "name": "Varun",
 *     "email": "varun@example.com",
 *     "role": "USER"
 *   }
 * }
 */
public class AuthResponse {

    private String token;
    private String tokenType = "Bearer";
    private UserResponse user;

    public AuthResponse(String token, UserResponse user) {
        this.token = token;
        this.user = user;
    }

    public String getToken()        { return token; }
    public String getTokenType()    { return tokenType; }
    public UserResponse getUser()   { return user; }
}
