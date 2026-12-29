package com.varun.eventmanagement.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.varun.eventmanagement.validation.DateRangeAware;
import com.varun.eventmanagement.validation.ValidDateRange;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Request DTO for creating a new Event.
 *
 * Invariant: availableSeats cannot be provided by the client;
 * it is automatically initialized to totalSeats on creation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ValidDateRange
public class CreateEventRequest implements DateRangeAware {

    @NotBlank(message = "Event title is required")
    @Size(min = 3, max = 200, message = "Event title must be between 3 and 200 characters")
    private String title;

    @Size(max = 5000, message = "Description cannot exceed 5000 characters")
    private String description;

    @NotBlank(message = "Category is required")
    @Size(min = 2, max = 100, message = "Category must be between 2 and 100 characters")
    private String category;

    @NotBlank(message = "Location is required")
    @Size(min = 2, max = 255, message = "Location must be between 2 and 255 characters")
    private String location;

    @NotNull(message = "Start date/time is required")
    @Future(message = "Start date/time must be in the future")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime startDateTime;

    @NotNull(message = "End date/time is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime endDateTime;

    @NotNull(message = "Total seats is required")
    @Positive(message = "Total seats must be a positive integer greater than zero")
    private Integer totalSeats;
}
