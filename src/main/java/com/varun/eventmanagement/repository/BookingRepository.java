package com.varun.eventmanagement.repository;

import com.varun.eventmanagement.entity.Booking;
import com.varun.eventmanagement.entity.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long>, JpaSpecificationExecutor<Booking> {

    List<Booking> findByEventId(Long eventId);

    List<Booking> findByEventIdAndStatus(Long eventId, BookingStatus status);

    long countByEventIdAndStatus(Long eventId, BookingStatus status);

    /**
     * Checks if a user already has an active booking (CONFIRMED or WAITLISTED) for an event.
     */
    boolean existsByUserIdAndEventIdAndStatusIn(Long userId, Long eventId, Collection<BookingStatus> statuses);

    /**
     * Finds the next eligible waitlisted booking in deterministic FIFO ordering:
     * primary order by bookedAt ASC, tie-breaker on ID ASC.
     */
    Optional<Booking> findFirstByEventIdAndStatusOrderByBookedAtAscIdAsc(Long eventId, BookingStatus status);

    /**
     * Retrieves all bookings for a specific user.
     */
    List<Booking> findByUserId(Long userId);

    /**
     * Retrieves paginated bookings for a specific user.
     */
    Page<Booking> findByUserId(Long userId, Pageable pageable);
}
