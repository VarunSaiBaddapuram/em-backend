package com.varun.eventmanagement.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Incoming request body for creating or updating an Event.
 *
 * Notice: 'availableSeats' is intentionally absent. Clients can NEVER specify
 * or overwrite availableSeats directly. On creation, availableSeats is initialized
 * to totalSeats. On update, availableSeats is adjusted while preserving existing bookings.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventRequest {

    @NotBlank(message = "Event title is required")
    @Size(max = 200, message = "Event title cannot exceed 200 characters")
    private String title;

    @Size(max = 5000, message = "Description cannot exceed 5000 characters")
    private String description;

    @NotBlank(message = "Category is required")
    @Size(max = 100, message = "Category cannot exceed 100 characters")
    private String category;

    @NotBlank(message = "Location is required")
    @Size(max = 255, message = "Location cannot exceed 255 characters")
    private String location;

    /**
     * When the event starts. Must be a future date/time.
     * Accepted format: "yyyy-MM-dd'T'HH:mm:ss" (e.g., 2026-11-01T10:00:00)
     */
    @NotNull(message = "Start date/time is required")
    @Future(message = "Start date/time must be in the future")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime startDateTime;

    /**
     * When the event ends. Must be provided and strictly after startDateTime.
     * Accepted format: "yyyy-MM-dd'T'HH:mm:ss" (e.g., 2026-11-01T18:00:00)
     */
    @NotNull(message = "End date/time is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime endDateTime;

    @NotNull(message = "Total seats is required")
    @Min(value = 1, message = "Total seats must be at least 1")
    private Integer totalSeats;
}
