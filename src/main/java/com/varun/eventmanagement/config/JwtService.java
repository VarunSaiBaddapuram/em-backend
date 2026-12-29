package com.varun.eventmanagement.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.function.Function;

/**
 * JWT utility service for generating, parsing, and validating JSON Web Tokens.
 *
 * Token structure (JWT = header.payload.signature):
 *  header   : { "alg": "HS256" }
 *  payload  : { "sub": "user@email.com", "iat": <issued-at>, "exp": <expiry> }
 *  signature: HMAC-SHA256(base64(header) + "." + base64(payload), secretKey)
 *
 * Using JJWT 0.12.x (modern API — no deprecated methods):
 *  - Jwts.builder()  → create token
 *  - Jwts.parser()   → parse and verify token
 *  - Keys.hmacShaKeyFor() → derive SecretKey from raw bytes
 *
 * The secret and expiration are read from application.properties / environment
 * variables so they are NEVER hardcoded in source code.
 */
@Service
public class JwtService {

    /**
     * Base64-encoded HMAC-SHA256 signing key.
     * Injected from: app.jwt.secret in application.properties.
     * In production override via environment variable: APP_JWT_SECRET
     */
    @Value("${app.jwt.secret}")
    private String secret;

    /**
     * Token lifetime in milliseconds.
     * Injected from: app.jwt.expiration-ms in application.properties.
     * Default: 86400000 (24 hours).
     */
    @Value("${app.jwt.expiration-ms}")
    private long expirationMs;

    // -------------------------------------------------------------------------
    // Token Generation
    // -------------------------------------------------------------------------

    /**
     * Generates a signed JWT token for the given user.
     *
     * Subject  = user's email (the unique identifier / username in this app).
     * IssuedAt = now.
     * Expiry   = now + expirationMs.
     * Signed   with HMAC-SHA256 using the configured secret key.
     */
    public String generateToken(UserDetails userDetails) {
        return Jwts.builder()
                .subject(userDetails.getUsername())          // email
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + expirationMs))
                .signWith(getSigningKey())                   // HS256 auto-selected
                .compact();
    }

    // -------------------------------------------------------------------------
    // Token Validation
    // -------------------------------------------------------------------------

    /**
     * Returns true if the token is valid for the given user:
     *  1. The subject (email) in the token matches the UserDetails username.
     *  2. The token has not expired.
     *
     * Called by JwtAuthFilter on every protected request.
     */
    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return username.equals(userDetails.getUsername()) && !isTokenExpired(token);
    }

    // -------------------------------------------------------------------------
    // Claims Extraction
    // -------------------------------------------------------------------------

    /**
     * Extracts the subject (email) from the token.
     * This is what we use to look up the user from the database.
     */
    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    /**
     * Generic claim extractor — takes a function that maps Claims → T.
     * Allows callers to extract any field without duplicating the parsing logic.
     *
     * Example: extractClaim(token, Claims::getExpiration)
     */
    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private boolean isTokenExpired(String token) {
        return extractClaim(token, Claims::getExpiration).before(new Date());
    }

    /**
     * Parses and verifies the full token, returning the Claims payload.
     * JJWT 0.12.x throws typed exceptions for specific failure modes:
     *  - ExpiredJwtException       → token past expiry date
     *  - MalformedJwtException     → not a valid JWT format
     *  - SignatureException         → signature doesn't match (tampered token)
     *  - UnsupportedJwtException   → algorithm not supported
     *
     * These exceptions propagate up to JwtAuthFilter which handles them.
     */
    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())   // verify signature
                .build()
                .parseSignedClaims(token)      // parse and verify
                .getPayload();                 // return body claims
    }

    /**
     * Decodes the Base64-encoded secret and derives an HMAC-SHA256 SecretKey.
     * The key must be at least 256 bits (32 bytes) for HS256 — enforced by JJWT.
     */
    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secret);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
