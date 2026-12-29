package com.varun.eventmanagement.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a requested resource (Event, Booking, User) is not found.
 * Maps to HTTP 404 Not Found.
 *
 * Example usage:
 *   throw new ResourceNotFoundException("Event not found with ID: " + id);
 *
 * @ResponseStatus causes Spring to automatically return a 404 if this exception
 * is thrown from a controller and no @ExceptionHandler catches it first.
 * Our GlobalExceptionHandler also catches it explicitly for a consistent JSON body.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
