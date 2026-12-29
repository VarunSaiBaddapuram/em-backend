package com.varun.eventmanagement.service;

import com.varun.eventmanagement.dto.CreateEventRequest;
import com.varun.eventmanagement.dto.EventResponse;
import com.varun.eventmanagement.dto.PageResponse;
import com.varun.eventmanagement.dto.UpdateEventRequest;
import com.varun.eventmanagement.entity.BookingStatus;
import com.varun.eventmanagement.entity.Event;
import com.varun.eventmanagement.exception.BadRequestException;
import com.varun.eventmanagement.exception.ConflictException;
import com.varun.eventmanagement.exception.ResourceNotFoundException;
import com.varun.eventmanagement.repository.BookingRepository;
import com.varun.eventmanagement.repository.EventRepository;
import com.varun.eventmanagement.repository.EventSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Business logic for Event CRUD operations and invariant enforcement.
 */
@Service
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepository;
    private final BookingRepository bookingRepository;

    /**
     * Whitelist of permitted sort fields to prevent SQL injection or runtime query failures.
     */
    private static final Set<String> ALLOWED_SORT_FIELDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "id", "title", "category", "location", "startDateTime", "endDateTime", "totalSeats", "availableSeats", "createdAt", "updatedAt"
    )));

    /**
     * Creates a new event with totalSeats initialized to availableSeats.
     */
    @Transactional
    public EventResponse createEvent(CreateEventRequest request) {
        validateDateRange(request.getStartDateTime(), request.getEndDateTime());

        Event event = Event.builder()
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .category(request.getCategory().trim())
                .location(request.getLocation().trim())
                .startDateTime(request.getStartDateTime())
                .endDateTime(request.getEndDateTime())
                .totalSeats(request.getTotalSeats())
                .availableSeats(request.getTotalSeats()) // Invariant: availableSeats == totalSeats on creation
                .build();

        Event savedEvent = eventRepository.save(event);
        return mapToResponse(savedEvent);
    }

    /**
     * Retrieves a paginated, sorted, and filtered list of events at database query level.
     */
    @Transactional(readOnly = true)
    public PageResponse<EventResponse> getAllEvents(
            String category,
            String location,
            LocalDateTime startDateFrom,
            LocalDateTime startDateTo,
            int page,
            int size,
            String sortBy,
            String direction) {

        if (page < 0) {
            throw new BadRequestException("Page index cannot be less than 0");
        }
        if (size <= 0 || size > 100) {
            throw new BadRequestException("Page size must be between 1 and 100");
        }

        if (sortBy == null || !ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new BadRequestException("Invalid sortBy field '" + sortBy + "'. Allowed fields: " + ALLOWED_SORT_FIELDS);
        }

        Sort.Direction sortDirection;
        if ("desc".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.DESC;
        } else if ("asc".equalsIgnoreCase(direction) || direction == null) {
            sortDirection = Sort.Direction.ASC;
        } else {
            throw new BadRequestException("Invalid direction '" + direction + "'. Must be 'asc' or 'desc'");
        }

        // Deterministic sorting: primary sort by chosen field, tie-breaker on ID
        Sort sort = Sort.by(sortDirection, sortBy).and(Sort.by(sortDirection, "id"));
        Pageable pageable = PageRequest.of(page, size, sort);

        Specification<Event> spec = EventSpecifications.withFilters(category, location, startDateFrom, startDateTo);
        Page<Event> eventPage = eventRepository.findAll(spec, pageable);

        return PageResponse.<EventResponse>builder()
                .content(eventPage.getContent().stream().map(this::mapToResponse).toList())
                .pageNumber(eventPage.getNumber())
                .pageSize(eventPage.getSize())
                .totalElements(eventPage.getTotalElements())
                .totalPages(eventPage.getTotalPages())
                .isFirst(eventPage.isFirst())
                .isLast(eventPage.isLast())
                .hasNext(eventPage.hasNext())
                .hasPrevious(eventPage.hasPrevious())
                .build();
    }

    /**
     * Retrieves an event by its ID. Throws 404 ResourceNotFoundException if missing.
     */
    @Transactional(readOnly = true)
    public EventResponse getEventById(Long id) {
        Event event = findEventByIdOrThrow(id);
        return mapToResponse(event);
    }

    /**
     * Updates an event, enforcing booking integrity and seat count consistency.
     */
    @Transactional
    public EventResponse updateEvent(Long id, UpdateEventRequest request) {
        validateDateRange(request.getStartDateTime(), request.getEndDateTime());

        Event event = findEventByIdOrThrow(id);

        // Calculate booked seats
        int bookedSeats = event.getTotalSeats() - event.getAvailableSeats();
        long activeBookingsInDb = bookingRepository.countByEventIdAndStatus(id, BookingStatus.CONFIRMED);
        int reservedSeats = Math.max(bookedSeats, (int) activeBookingsInDb);

        // Business rule: totalSeats cannot be reduced below already confirmed reservations
        if (request.getTotalSeats() < reservedSeats) {
            throw new ConflictException(String.format(
                    "Cannot reduce totalSeats to %d. There are already %d confirmed reservation(s).",
                    request.getTotalSeats(), reservedSeats
            ));
        }

        // Maintain available seats consistency
        int newAvailableSeats = request.getTotalSeats() - reservedSeats;

        event.setTitle(request.getTitle().trim());
        event.setDescription(request.getDescription());
        event.setCategory(request.getCategory().trim());
        event.setLocation(request.getLocation().trim());
        event.setStartDateTime(request.getStartDateTime());
        event.setEndDateTime(request.getEndDateTime());
        event.setTotalSeats(request.getTotalSeats());
        event.setAvailableSeats(newAvailableSeats);

        Event updatedEvent = eventRepository.save(event);
        return mapToResponse(updatedEvent);
    }

    /**
     * Safe Event Deletion Policy:
     * - An event with confirmed bookings CANNOT be deleted.
     * - Throws HTTP 409 Conflict to protect booking history and avoid foreign-key constraint violations.
     * - Only events with zero active bookings may be safely removed.
     */
    @Transactional
    public void deleteEvent(Long id) {
        Event event = findEventByIdOrThrow(id);

        int bookedSeats = event.getTotalSeats() - event.getAvailableSeats();
        long activeBookings = bookingRepository.countByEventIdAndStatus(id, BookingStatus.CONFIRMED);
        int totalActiveBookings = Math.max(bookedSeats, (int) activeBookings);

        if (totalActiveBookings > 0) {
            throw new ConflictException(String.format(
                    "Cannot delete event '%s' (ID: %d) because it has %d active booking(s). Please cancel all bookings prior to deletion.",
                    event.getTitle(), id, totalActiveBookings
            ));
        }

        eventRepository.delete(event);
    }

    private Event findEventByIdOrThrow(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with ID: " + id));
    }

    private void validateDateRange(LocalDateTime startDateTime, LocalDateTime endDateTime) {
        if (startDateTime != null && endDateTime != null && !endDateTime.isAfter(startDateTime)) {
            throw new BadRequestException("Event endDateTime must be strictly after startDateTime");
        }
    }

    public EventResponse mapToResponse(Event event) {
        return EventResponse.builder()
                .id(event.getId())
                .title(event.getTitle())
                .description(event.getDescription())
                .category(event.getCategory())
                .location(event.getLocation())
                .startDateTime(event.getStartDateTime())
                .endDateTime(event.getEndDateTime())
                .totalSeats(event.getTotalSeats())
                .availableSeats(event.getAvailableSeats())
                .createdAt(event.getCreatedAt())
                .updatedAt(event.getUpdatedAt())
                .build();
    }
}
