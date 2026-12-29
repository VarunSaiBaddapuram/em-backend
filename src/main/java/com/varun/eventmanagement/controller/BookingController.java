package com.varun.eventmanagement.controller;

import com.varun.eventmanagement.dto.BookingResponse;
import com.varun.eventmanagement.dto.PageResponse;
import com.varun.eventmanagement.entity.BookingStatus;
import com.varun.eventmanagement.entity.User;
import com.varun.eventmanagement.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for Booking operations.
 */
@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
@Tag(name = "Bookings", description = "Endpoints for seat reservation, cancellation, and waitlist management")
@SecurityRequirement(name = "BearerAuth")
public class BookingController {

    private final BookingService bookingService;

    /**
     * Create a booking for an event.
     * The authenticated user is derived directly from the security context.
     * Returns 201 Created for both CONFIRMED and WAITLISTED bookings.
     */
    @Operation(summary = "Create a booking for an event", description = "Reserves a seat if available; otherwise waitlists the booking. Rejects duplicate active bookings.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Booking created (CONFIRMED or WAITLISTED)"),
            @ApiResponse(responseCode = "400", description = "Event has already started or ended"),
            @ApiResponse(responseCode = "404", description = "Event not found"),
            @ApiResponse(responseCode = "409", description = "User already has an active booking for this event")
    })
    @PostMapping("/events/{eventId}")
    public ResponseEntity<BookingResponse> createBooking(
            @PathVariable Long eventId,
            @AuthenticationPrincipal User currentUser) {
        BookingResponse booking = bookingService.createBooking(eventId, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(booking);
    }

    /**
     * Cancel an existing booking.
     * Regular users may only cancel their own bookings; ADMIN users may cancel any booking.
     */
    @Operation(summary = "Cancel a booking", description = "Cancels a booking. If confirmed, automatically promotes the next eligible waitlisted booking (FIFO).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Booking successfully cancelled"),
            @ApiResponse(responseCode = "403", description = "Forbidden - cannot cancel another user's booking"),
            @ApiResponse(responseCode = "404", description = "Booking not found"),
            @ApiResponse(responseCode = "409", description = "Booking is already cancelled")
    })
    @DeleteMapping("/{bookingId}")
    public ResponseEntity<BookingResponse> cancelBooking(
            @PathVariable Long bookingId,
            @AuthenticationPrincipal User currentUser) {
        BookingResponse response = bookingService.cancelBooking(bookingId, currentUser);
        return ResponseEntity.ok(response);
    }

    /**
     * View bookings for the currently authenticated user with pagination and sorting.
     */
    @Operation(summary = "Get current user's bookings", description = "Retrieves paginated bookings belonging to the authenticated caller.")
    @GetMapping("/me")
    public ResponseEntity<PageResponse<BookingResponse>> getMyBookings(
            @AuthenticationPrincipal User currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "bookedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        PageResponse<BookingResponse> response = bookingService.getMyBookings(currentUser, page, size, sortBy, direction);
        return ResponseEntity.ok(response);
    }

    /**
     * View all bookings across all users with pagination and optional filtering (ADMIN only).
     */
    @Operation(summary = "Get all bookings (ADMIN only)", description = "Retrieves paginated bookings across all users with optional filtering by eventId and status.")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PageResponse<BookingResponse>> getAllBookings(
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "bookedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        PageResponse<BookingResponse> response = bookingService.getAllBookings(eventId, status, page, size, sortBy, direction);
        return ResponseEntity.ok(response);
    }
}
