package com.varun.eventmanagement.repository;

import com.varun.eventmanagement.entity.Booking;
import com.varun.eventmanagement.entity.BookingStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * Spring Data JPA Specifications for dynamic filtering of Bookings at database level.
 */
public class BookingSpecifications {

    private BookingSpecifications() {
        // Utility class
    }

    public static Specification<Booking> withFilters(Long eventId, BookingStatus status) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (eventId != null) {
                predicates.add(cb.equal(root.get("event").get("id"), eventId));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
