package com.varun.eventmanagement.listener;

import com.varun.eventmanagement.event.BookingCancelledEvent;
import com.varun.eventmanagement.event.BookingConfirmedEvent;
import com.varun.eventmanagement.event.BookingPromotedEvent;
import com.varun.eventmanagement.event.BookingWaitlistedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Event listener that outputs meaningful notifications for booking lifecycle events.
 *
 * Transaction Timing Guarantee:
 * - Uses TransactionPhase.AFTER_COMMIT to ensure that notification messages are dispatched
 *   only after the enclosing database transaction has successfully committed.
 * - If a transaction rolls back, no spurious notifications are published.
 * - Any exception during notification dispatch is trapped to prevent breaking transaction completion.
 */
@Component
@Slf4j
public class BookingNotificationListener {

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBookingConfirmed(BookingConfirmedEvent event) {
        try {
            log.info("[NOTIFICATION: BOOKING CONFIRMED] Booking #{} confirmed for user '{}' ({}) on event '{}' (ID: {}).",
                    event.getBookingId(), event.getUserEmail(), event.getUserId(), event.getEventTitle(), event.getEventId());
        } catch (Exception ex) {
            log.error("Failed to process BookingConfirmed notification", ex);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBookingWaitlisted(BookingWaitlistedEvent event) {
        try {
            log.info("[NOTIFICATION: BOOKING WAITLISTED] Booking #{} waitlisted for user '{}' ({}) on event '{}' (ID: {}). All seats are currently occupied.",
                    event.getBookingId(), event.getUserEmail(), event.getUserId(), event.getEventTitle(), event.getEventId());
        } catch (Exception ex) {
            log.error("Failed to process BookingWaitlisted notification", ex);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBookingPromoted(BookingPromotedEvent event) {
        try {
            log.info("[NOTIFICATION: WAITLIST PROMOTION] Waitlisted booking #{} promoted to CONFIRMED for user '{}' ({}) on event '{}' (ID: {}). Seat reserved successfully.",
                    event.getBookingId(), event.getUserEmail(), event.getUserId(), event.getEventTitle(), event.getEventId());
        } catch (Exception ex) {
            log.error("Failed to process BookingPromoted notification", ex);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBookingCancelled(BookingCancelledEvent event) {
        try {
            log.info("[NOTIFICATION: BOOKING CANCELLED] Booking #{} (previously {}) cancelled for user '{}' on event '{}' (ID: {}).",
                    event.getBookingId(), event.getPreviousStatus(), event.getUserEmail(), event.getEventTitle(), event.getEventId());
        } catch (Exception ex) {
            log.error("Failed to process BookingCancelled notification", ex);
        }
    }
}
