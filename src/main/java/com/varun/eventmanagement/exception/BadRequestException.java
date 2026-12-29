package com.varun.eventmanagement.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a request violates a business rule.
 * Maps to HTTP 400 Bad Request.
 *
 * Examples of when to use this:
 *  - Trying to book an event with no available seats.
 *  - Trying to cancel a booking that is already cancelled.
 *  - Event endDateTime is not after startDateTime.
 *  - Trying to reduce totalSeats below the already-booked count.
 *
 * This is distinct from validation errors (which use @Valid and are caught
 * separately in GlobalExceptionHandler) — BadRequestException represents
 * business-level rules that cannot be expressed with Bean Validation annotations.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
