package com.varun.eventmanagement.event;

import com.varun.eventmanagement.entity.BookingStatus;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDateTime;

@Getter
@RequiredArgsConstructor
public class BookingCancelledEvent {
    private final Long bookingId;
    private final Long eventId;
    private final String eventTitle;
    private final Long userId;
    private final String userEmail;
    private final BookingStatus previousStatus;
    private final LocalDateTime timestamp = LocalDateTime.now();
}
