package com.varun.eventmanagement.entity;

/**
 * Represents the roles a user can have in the system.
 * Stored as a STRING in the database for readability and safe schema migrations.
 *
 * USER  - A regular authenticated user who can view events and manage their own bookings.
 * ADMIN - A privileged user who can create, update, and delete events, and view all bookings.
 *
 * Note: ADMIN accounts are never created via public registration — they are seeded by the application.
 */
public enum Role {
    USER,
    ADMIN
}
