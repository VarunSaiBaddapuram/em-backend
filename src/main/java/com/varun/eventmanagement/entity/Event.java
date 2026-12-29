package com.varun.eventmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Represents a schedulable event in the system.
 *
 * Design decisions:
 * - startDateTime and endDateTime replace the earlier single eventDate field,
 *   supporting events that span a time range and enabling the end-after-start
 *   business rule to be enforced at the service layer.
 * - availableSeats is maintained by the BookingService — it is decremented
 *   when a booking is CONFIRMED and restored when a booking is CANCELLED.
 *   It must never go below zero; this is enforced at the service layer.
 * - createdAt is set once and never updated (updatable = false).
 * - updatedAt is refreshed automatically on every persist/merge by Hibernate.
 * - description uses columnDefinition = "TEXT" to support long descriptions
 *   without truncation.
 */
@Entity
@Table(name = "events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Short, human-readable name of the event. Cannot be blank. */
    @Column(nullable = false)
    private String title;

    /** Optional detailed description. Stored as TEXT to support long content. */
    @Column(columnDefinition = "TEXT")
    private String description;

    /**
     * Logical category (e.g., "Tech", "Music", "Sports").
     * Used for filtering events by category.
     */
    @Column(nullable = false)
    private String category;

    /** Physical or virtual location of the event. */
    @Column(nullable = false)
    private String location;

    /**
     * When the event starts. Must be in the future at creation time.
     * Validated at the service layer: startDateTime must be before endDateTime.
     */
    @Column(nullable = false)
    private LocalDateTime startDateTime;

    /**
     * When the event ends.
     * Validated at the service layer: endDateTime must be after startDateTime.
     */
    @Column(nullable = false)
    private LocalDateTime endDateTime;

    /**
     * Maximum number of attendees. Must be a positive integer.
     * Set at creation time. If updated, the service recalculates availableSeats
     * carefully to avoid corrupting existing booking counts.
     */
    @Column(nullable = false)
    private Integer totalSeats;

    /**
     * Current count of seats still open for booking.
     * Invariants enforced by BookingService:
     *   - availableSeats >= 0
     *   - availableSeats <= totalSeats
     * Never modified directly from a controller — always through BookingService.
     */
    @Column(nullable = false)
    private Integer availableSeats;

    /** Audit field — set automatically when the record is first saved. */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Audit field — updated automatically on every save/merge by Hibernate. */
    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}