package com.varun.eventmanagement.entity;

/**
 * Lifecycle states for a Booking record.
 *
 * CONFIRMED   - The booking is active; seats are reserved. Default state on creation.
 * WAITLISTED  - The event is full; user is on a waitlist (for future implementation).
 * CANCELLED   - The user cancelled the booking; seats are returned to the event.
 *
 * Stored as a STRING in the database so the status is human-readable in queries.
 */
public enum BookingStatus {
    CONFIRMED,
    WAITLISTED,
    CANCELLED
}
