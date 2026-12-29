package com.varun.eventmanagement.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Validates cross-field rule: endDateTime must be strictly after startDateTime.
 */
public class DateRangeValidator implements ConstraintValidator<ValidDateRange, DateRangeAware> {

    @Override
    public boolean isValid(DateRangeAware target, ConstraintValidatorContext context) {
        if (target == null) {
            return true;
        }

        if (target.getStartDateTime() == null || target.getEndDateTime() == null) {
            // Null checks are handled by @NotNull on individual fields
            return true;
        }

        boolean isValid = target.getEndDateTime().isAfter(target.getStartDateTime());
        if (!isValid) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("endDateTime")
                    .addConstraintViolation();
        }

        return isValid;
    }
}
