package com.varun.eventmanagement.event;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDateTime;

@Getter
@RequiredArgsConstructor
public class BookingWaitlistedEvent {
    private final Long bookingId;
    private final Long eventId;
    private final String eventTitle;
    private final Long userId;
    private final String userEmail;
    private final LocalDateTime timestamp = LocalDateTime.now();
}
