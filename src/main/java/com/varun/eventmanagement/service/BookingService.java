package com.varun.eventmanagement.service;

import com.varun.eventmanagement.dto.BookingResponse;
import com.varun.eventmanagement.dto.PageResponse;
import com.varun.eventmanagement.entity.Booking;
import com.varun.eventmanagement.entity.BookingStatus;
import com.varun.eventmanagement.entity.Event;
import com.varun.eventmanagement.entity.Role;
import com.varun.eventmanagement.entity.User;
import com.varun.eventmanagement.event.BookingCancelledEvent;
import com.varun.eventmanagement.event.BookingConfirmedEvent;
import com.varun.eventmanagement.event.BookingPromotedEvent;
import com.varun.eventmanagement.event.BookingWaitlistedEvent;
import com.varun.eventmanagement.exception.BadRequestException;
import com.varun.eventmanagement.exception.ConflictException;
import com.varun.eventmanagement.exception.InvalidBookingException;
import com.varun.eventmanagement.exception.ResourceNotFoundException;
import com.varun.eventmanagement.repository.BookingRepository;
import com.varun.eventmanagement.repository.BookingSpecifications;
import com.varun.eventmanagement.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Service managing the complete Booking lifecycle with transactional integrity
 * and database-level pessimistic locking for concurrency safety.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BookingService {

    private final BookingRepository bookingRepository;
    private final EventRepository eventRepository;
    private final org.springframework.context.ApplicationEventPublisher eventPublisher;

    private static final Set<String> ALLOWED_SORT_FIELDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "id", "bookedAt", "status", "updatedAt"
    )));

    /**
     * Creates a new booking for the given event by the authenticated user.
     *
     * Concurrency Strategy:
     * - Uses a pessimistic write lock (SELECT ... FOR UPDATE) on the event row.
     * - Evaluates seat availability, decrements seats, and writes the booking record
     *   within the exact same database transaction.
     * - If availableSeats > 0, reserves 1 seat and marks booking CONFIRMED.
     * - If availableSeats <= 0, marks booking WAITLISTED (seats remain 0).
     */
    @Transactional
    public BookingResponse createBooking(Long eventId, User currentUser) {
        // 1. Acquire pessimistic write lock on the event
        Event event = eventRepository.findByIdWithPessimisticLock(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with ID: " + eventId));

        // 2. Booking Eligibility Policy: Cannot book an event that has already started or ended
        LocalDateTime now = LocalDateTime.now();
        if (event.getStartDateTime().isBefore(now)) {
            throw new InvalidBookingException("Cannot book an event that has already started or completed.");
        }

        // 3. Duplicate booking check: User cannot hold multiple active (CONFIRMED/WAITLISTED) bookings
        boolean hasActiveBooking = bookingRepository.existsByUserIdAndEventIdAndStatusIn(
                currentUser.getId(),
                eventId,
                List.of(BookingStatus.CONFIRMED, BookingStatus.WAITLISTED)
        );

        if (hasActiveBooking) {
            throw new ConflictException("You already have an active (CONFIRMED or WAITLISTED) booking for this event.");
        }

        // 4. Reserve seat or waitlist
        BookingStatus status;
        if (event.getAvailableSeats() > 0) {
            event.setAvailableSeats(event.getAvailableSeats() - 1);
            eventRepository.save(event);
            status = BookingStatus.CONFIRMED;
            log.info("Reserved seat for user {} on event {}. Remaining available seats: {}",
                    currentUser.getId(), eventId, event.getAvailableSeats());
        } else {
            status = BookingStatus.WAITLISTED;
            log.info("Event {} is fully booked. User {} placed on WAITLIST.", eventId, currentUser.getId());
        }

        Booking booking = Booking.builder()
                .user(currentUser)
                .event(event)
                .status(status)
                .build();

        Booking savedBooking = bookingRepository.save(booking);

        if (status == BookingStatus.CONFIRMED) {
            eventPublisher.publishEvent(new BookingConfirmedEvent(
                    savedBooking.getId(), event.getId(), event.getTitle(), currentUser.getId(), currentUser.getEmail()
            ));
        } else {
            eventPublisher.publishEvent(new BookingWaitlistedEvent(
                    savedBooking.getId(), event.getId(), event.getTitle(), currentUser.getId(), currentUser.getEmail()
            ));
        }

        return mapToResponse(savedBooking);
    }

    /**
     * Cancels an existing booking.
     *
     * Rules:
     * - A USER may only cancel their own booking.
     * - An ADMIN may cancel any booking.
     * - Already CANCELLED bookings cannot be cancelled again.
     * - Cancelling a WAITLISTED booking does not release a seat.
     * - Cancelling a CONFIRMED booking releases a seat and automatically promotes the
     *   oldest WAITLISTED booking (FIFO) to CONFIRMED.
     */
    @Transactional
    public BookingResponse cancelBooking(Long bookingId, User currentUser) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with ID: " + bookingId));

        // Ownership and permission check
        boolean isOwner = booking.getUser().getId().equals(currentUser.getId());
        boolean isAdmin = currentUser.getRole() == Role.ADMIN;

        if (!isOwner && !isAdmin) {
            throw new AccessDeniedException("You are not authorized to cancel this booking.");
        }

        // Check if already cancelled
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new ConflictException("Booking ID " + bookingId + " is already CANCELLED.");
        }

        // Lock event to maintain seat consistency and safe waitlist promotion
        Event event = eventRepository.findByIdWithPessimisticLock(booking.getEvent().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated event not found with ID: " + booking.getEvent().getId()));

        BookingStatus previousStatus = booking.getStatus();
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);

        if (previousStatus == BookingStatus.CONFIRMED) {
            // Find next eligible waitlisted booking in deterministic FIFO order (bookedAt ASC, id ASC)
            Optional<Booking> waitlistedBookingOpt = bookingRepository
                    .findFirstByEventIdAndStatusOrderByBookedAtAscIdAsc(event.getId(), BookingStatus.WAITLISTED);

            if (waitlistedBookingOpt.isPresent()) {
                Booking promoted = waitlistedBookingOpt.get();
                // Double-promotion guard
                if (promoted.getStatus() == BookingStatus.WAITLISTED) {
                    promoted.setStatus(BookingStatus.CONFIRMED);
                    bookingRepository.save(promoted);
                    log.info("Auto-promoted waitlisted booking {} to CONFIRMED for event {}", promoted.getId(), event.getId());
                    // Direct seat transfer: the released seat is transferred to the promoted booking without changing count

                    eventPublisher.publishEvent(new BookingPromotedEvent(
                            promoted.getId(), event.getId(), event.getTitle(),
                            promoted.getUser().getId(), promoted.getUser().getEmail()
                    ));
                }
            } else {
                // No waitlisted booking exists: return released seat to event pool
                event.setAvailableSeats(event.getAvailableSeats() + 1);
                eventRepository.save(event);
                log.info("Released seat for event {}. New available seats: {}", event.getId(), event.getAvailableSeats());
            }
        }

        eventPublisher.publishEvent(new BookingCancelledEvent(
                booking.getId(), event.getId(), event.getTitle(),
                booking.getUser().getId(), booking.getUser().getEmail(), previousStatus
        ));

        return mapToResponse(booking);
    }

    /**
     * Retrieves paginated bookings for the currently authenticated user.
     */
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> getMyBookings(
            User currentUser,
            int page,
            int size,
            String sortBy,
            String direction) {

        Pageable pageable = buildPageable(page, size, sortBy, direction);
        Page<Booking> bookingPage = bookingRepository.findByUserId(currentUser.getId(), pageable);

        return mapToPageResponse(bookingPage);
    }

    /**
     * Retrieves paginated bookings across all events and users with optional filtering (ADMIN only).
     */
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> getAllBookings(
            Long eventId,
            BookingStatus status,
            int page,
            int size,
            String sortBy,
            String direction) {

        Pageable pageable = buildPageable(page, size, sortBy, direction);
        Specification<Booking> spec = BookingSpecifications.withFilters(eventId, status);
        Page<Booking> bookingPage = bookingRepository.findAll(spec, pageable);

        return mapToPageResponse(bookingPage);
    }

    private Pageable buildPageable(int page, int size, String sortBy, String direction) {
        if (page < 0) {
            throw new BadRequestException("Page index cannot be less than 0");
        }
        if (size <= 0 || size > 100) {
            throw new BadRequestException("Page size must be between 1 and 100");
        }

        if (sortBy == null || !ALLOWED_SORT_FIELDS.contains(sortBy)) {
            sortBy = "bookedAt";
        }

        Sort.Direction sortDirection = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(sortDirection, sortBy).and(Sort.by(sortDirection, "id"));

        return PageRequest.of(page, size, sort);
    }

    private PageResponse<BookingResponse> mapToPageResponse(Page<Booking> page) {
        return PageResponse.<BookingResponse>builder()
                .content(page.getContent().stream().map(this::mapToResponse).toList())
                .pageNumber(page.getNumber())
                .pageSize(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .isFirst(page.isFirst())
                .isLast(page.isLast())
                .hasNext(page.hasNext())
                .hasPrevious(page.hasPrevious())
                .build();
    }

    public BookingResponse mapToResponse(Booking booking) {
        Event event = booking.getEvent();
        User user = booking.getUser();

        return BookingResponse.builder()
                .id(booking.getId())
                .eventId(event != null ? event.getId() : null)
                .eventTitle(event != null ? event.getTitle() : null)
                .eventCategory(event != null ? event.getCategory() : null)
                .eventLocation(event != null ? event.getLocation() : null)
                .eventStartDateTime(event != null ? event.getStartDateTime() : null)
                .eventEndDateTime(event != null ? event.getEndDateTime() : null)
                .userId(user != null ? user.getId() : null)
                .userName(user != null ? user.getName() : null)
                .userEmail(user != null ? user.getEmail() : null)
                .status(booking.getStatus())
                .bookedAt(booking.getBookedAt())
                .updatedAt(booking.getUpdatedAt())
                .build();
    }
}
