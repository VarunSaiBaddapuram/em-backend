package com.varun.eventmanagement;

import com.varun.eventmanagement.entity.BookingStatus;
import com.varun.eventmanagement.entity.Event;
import com.varun.eventmanagement.entity.Role;
import com.varun.eventmanagement.entity.User;
import com.varun.eventmanagement.repository.BookingRepository;
import com.varun.eventmanagement.repository.EventRepository;
import com.varun.eventmanagement.repository.UserRepository;
import com.varun.eventmanagement.service.BookingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class BookingConcurrencyIntegrationTest {

    @Autowired
    private BookingService bookingService;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Simultaneous requests for the final available seat result in exactly one CONFIRMED booking and remainder WAITLISTED")
    void testConcurrentBookingForLastAvailableSeat() throws InterruptedException {
        final int THREAD_COUNT = 10;
        final int TOTAL_SEATS = 1;

        // 1. Create an event with exactly 1 available seat
        Event event = eventRepository.save(Event.builder()
                .title("High Demand Flash Event " + System.currentTimeMillis())
                .category("CONCURRENT_TEST")
                .location("Online")
                .startDateTime(LocalDateTime.now().plusDays(10))
                .endDateTime(LocalDateTime.now().plusDays(10).plusHours(2))
                .totalSeats(TOTAL_SEATS)
                .availableSeats(TOTAL_SEATS)
                .build());

        // 2. Prepare 10 distinct users in the database
        List<User> users = new ArrayList<>();
        for (int i = 0; i < THREAD_COUNT; i++) {
            User user = userRepository.save(User.builder()
                    .name("User_" + i)
                    .email("concurrent_user_" + i + "_" + System.currentTimeMillis() + "@test.com")
                    .password(passwordEncoder.encode("Pass123!"))
                    .role(Role.USER)
                    .build());
            users.add(user);
        }

        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);
        CountDownLatch readyLatch = new CountDownLatch(THREAD_COUNT);
        CountDownLatch startGun = new CountDownLatch(1);
        CountDownLatch completionLatch = new CountDownLatch(THREAD_COUNT);

        AtomicInteger successfulCalls = new AtomicInteger(0);
        AtomicInteger failedCalls = new AtomicInteger(0);

        // 3. Fire all 10 booking requests concurrently
        for (int i = 0; i < THREAD_COUNT; i++) {
            final User user = users.get(i);
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startGun.await(); // All threads release at the exact same instant
                    bookingService.createBooking(event.getId(), user);
                    successfulCalls.incrementAndGet();
                } catch (Exception ex) {
                    failedCalls.incrementAndGet();
                } finally {
                    completionLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startGun.countDown(); // BANG! All 10 threads race for the 1 seat simultaneously
        boolean completedInTime = completionLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completedInTime).isTrue();
        assertThat(successfulCalls.get()).isEqualTo(THREAD_COUNT);

        // 4. Concurrency Invariant Verifications:
        // EXACTLY 1 booking must be CONFIRMED
        long confirmedCount = bookingRepository.countByEventIdAndStatus(event.getId(), BookingStatus.CONFIRMED);
        assertThat(confirmedCount).isEqualTo(1L);

        // REMAINING 9 bookings must be WAITLISTED
        long waitlistedCount = bookingRepository.countByEventIdAndStatus(event.getId(), BookingStatus.WAITLISTED);
        assertThat(waitlistedCount).isEqualTo(9L);

        // Seat count must never go below 0
        Event refreshedEvent = eventRepository.findById(event.getId()).orElseThrow();
        assertThat(refreshedEvent.getAvailableSeats()).isEqualTo(0);
        assertThat(refreshedEvent.getTotalSeats()).isEqualTo(1);
    }
}
