package com.varun.eventmanagement.repository;

import com.varun.eventmanagement.entity.Event;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Spring Data JPA Specifications for dynamic, database-level query filtering.
 * Filters are combined dynamically into an SQL WHERE clause using Predicates.
 */
public class EventSpecifications {

    private EventSpecifications() {
        // Utility class
    }

    /**
     * Builds a composite Specification combining optional filters:
     * - category (case-insensitive exact match)
     * - location (case-insensitive partial match)
     * - startDateFrom (startDateTime >= startDateFrom)
     * - startDateTo (startDateTime <= startDateTo)
     */
    public static Specification<Event> withFilters(
            String category,
            String location,
            LocalDateTime startDateFrom,
            LocalDateTime startDateTo) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (category != null && !category.trim().isEmpty()) {
                predicates.add(cb.equal(
                        cb.lower(root.get("category")),
                        category.trim().toLowerCase()
                ));
            }

            if (location != null && !location.trim().isEmpty()) {
                predicates.add(cb.like(
                        cb.lower(root.get("location")),
                        "%" + location.trim().toLowerCase() + "%"
                ));
            }

            if (startDateFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                        root.get("startDateTime"),
                        startDateFrom
                ));
            }

            if (startDateTo != null) {
                predicates.add(cb.lessThanOrEqualTo(
                        root.get("startDateTime"),
                        startDateTo
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
