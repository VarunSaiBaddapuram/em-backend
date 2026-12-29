package com.varun.eventmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Represents a user's reservation for an event.
 *
 * Relationships:
 * - Many bookings can belong to one User  (many-to-one, LAZY)
 * - Many bookings can belong to one Event (many-to-one, LAZY)
 *
 * Both relationships use FetchType.LAZY to avoid unnecessary joins when
 * loading a list of bookings without needing the full User or Event graph.
 * Data is loaded on demand when accessed within an open Hibernate session.
 *
 * Business rules enforced at the service layer (not DB level, because a
 * cancelled booking should allow re-booking):
 * - A user may NOT have two CONFIRMED/WAITLISTED bookings for the same event.
 * - A user may re-book an event if their previous booking is CANCELLED.
 * - A booking must not reduce availableSeats below 0.
 *
 * Database indexes on (user_id), (event_id), and the composite (user_id, event_id)
 * speed up the duplicate-booking check and all per-user or per-event queries.
 */
@Entity
@Table(
        name = "bookings",
        indexes = {
                @Index(name = "idx_bookings_user_id",    columnList = "user_id"),
                @Index(name = "idx_bookings_event_id",   columnList = "event_id"),
                @Index(name = "idx_bookings_user_event", columnList = "user_id, event_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * The user who made this booking.
     * LAZY fetch: user details are only loaded if explicitly accessed,
     * keeping list queries efficient.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /**
     * The event being booked.
     * LAZY fetch: event details loaded on demand to avoid a join on every
     * booking list query.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    /**
     * Current lifecycle state of this booking.
     * Stored as STRING so the value is readable in raw DB queries.
     *
     * CONFIRMED  → seats are counted against availableSeats.
     * WAITLISTED → event is full; user is queued (future feature).
     * CANCELLED  → booking is inactive; seats have been returned to the event.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status;

    /** When this booking record was first created. Never updated after insert. */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime bookedAt;

    /**
     * When this booking was last modified (e.g., status changed to CANCELLED).
     * Updated automatically by Hibernate on every merge operation.
     */
    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    /**
     * Safe toString that avoids triggering lazy-load proxies for user and event.
     * Printing a Booking in a log will not cause an unexpected DB query.
     */
    @Override
    public String toString() {
        return "Booking{id=" + id
                + ", userId=" + (user != null ? user.getId() : null)
                + ", eventId=" + (event != null ? event.getId() : null)
                + ", status=" + status
                + ", bookedAt=" + bookedAt + "}";
    }
}
