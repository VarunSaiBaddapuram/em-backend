package com.varun.eventmanagement.validation;

import java.time.LocalDateTime;

/**
 * Interface implemented by DTOs containing a date/time range.
 */
public interface DateRangeAware {
    LocalDateTime getStartDateTime();
    LocalDateTime getEndDateTime();
}
