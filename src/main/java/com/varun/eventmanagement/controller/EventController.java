package com.varun.eventmanagement.controller;

import com.varun.eventmanagement.dto.CreateEventRequest;
import com.varun.eventmanagement.dto.EventResponse;
import com.varun.eventmanagement.dto.PageResponse;
import com.varun.eventmanagement.dto.UpdateEventRequest;
import com.varun.eventmanagement.service.EventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * REST controller providing complete CRUD functionality for Events.
 *
 * Accepted Date-Time Format for all endpoints and queries:
 * ISO-8601 extended format: "yyyy-MM-dd'T'HH:mm:ss" (e.g. "2026-11-01T10:00:00")
 */
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
@Tag(name = "Events", description = "Endpoints for managing events (Public browsing, Admin CRUD)")
public class EventController {

    private final EventService eventService;

    /**
     * Create event (ADMIN only).
     * Initializes availableSeats to totalSeats.
     */
    @Operation(summary = "Create an event (ADMIN only)", security = @SecurityRequirement(name = "BearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Event successfully created"),
            @ApiResponse(responseCode = "400", description = "Validation failure or endDateTime before startDateTime"),
            @ApiResponse(responseCode = "403", description = "Forbidden - requires ADMIN role")
    })
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EventResponse> createEvent(@Valid @RequestBody CreateEventRequest request) {
        EventResponse created = eventService.createEvent(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Get all events with pagination, sorting, and database-level filtering (Public).
     */
    @Operation(summary = "Get all events with filters & pagination (Public)")
    @GetMapping
    public ResponseEntity<PageResponse<EventResponse>> getAllEvents(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDateTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "startDateTime") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {

        PageResponse<EventResponse> response = eventService.getAllEvents(
                category, location, startDateFrom, startDateTo, page, size, sortBy, direction
        );
        return ResponseEntity.ok(response);
    }

    /**
     * Get event by ID (Public).
     */
    @Operation(summary = "Get event by ID (Public)")
    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> getEventById(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.getEventById(id));
    }

    /**
     * Update event (ADMIN only).
     */
    @Operation(summary = "Update an event (ADMIN only)", security = @SecurityRequirement(name = "BearerAuth"))
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EventResponse> updateEvent(
            @PathVariable Long id,
            @Valid @RequestBody UpdateEventRequest request) {
        return ResponseEntity.ok(eventService.updateEvent(id, request));
    }

    /**
     * Delete event (ADMIN only).
     */
    @Operation(summary = "Delete an event (ADMIN only)", security = @SecurityRequirement(name = "BearerAuth"))
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteEvent(@PathVariable Long id) {
        eventService.deleteEvent(id);
        return ResponseEntity.noContent().build();
    }
}
