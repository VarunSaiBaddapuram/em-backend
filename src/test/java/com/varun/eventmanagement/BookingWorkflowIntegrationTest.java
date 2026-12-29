package com.varun.eventmanagement;

import com.varun.eventmanagement.config.JwtService;
import com.varun.eventmanagement.entity.Booking;
import com.varun.eventmanagement.entity.BookingStatus;
import com.varun.eventmanagement.entity.Event;
import com.varun.eventmanagement.entity.Role;
import com.varun.eventmanagement.entity.User;
import com.varun.eventmanagement.repository.BookingRepository;
import com.varun.eventmanagement.repository.EventRepository;
import com.varun.eventmanagement.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class BookingWorkflowIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    private User createTestUser(String prefix) {
        String email = prefix + "_" + System.currentTimeMillis() + "@test.com";
        return userRepository.save(User.builder()
                .name(prefix)
                .email(email)
                .password(passwordEncoder.encode("Pass123!"))
                .role(Role.USER)
                .build());
    }

    private Event createTestEvent(int totalSeats) {
        return eventRepository.save(Event.builder()
                .title("Booking Test Event " + System.currentTimeMillis())
                .category("TEST")
                .location("Online")
                .startDateTime(LocalDateTime.now().plusDays(5))
                .endDateTime(LocalDateTime.now().plusDays(5).plusHours(2))
                .totalSeats(totalSeats)
                .availableSeats(totalSeats)
                .build());
    }

    @Test
    @DisplayName("Successful booking reserves seat and creates CONFIRMED booking")
    void testSuccessfulBooking() throws Exception {
        User user = createTestUser("booker1");
        Event event = createTestEvent(5);
        String token = jwtService.generateToken(user);

        mockMvc.perform(post("/api/bookings/events/" + event.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.eventId").value(event.getId()))
                .andExpect(jsonPath("$.userId").value(user.getId()));

        Event updatedEvent = eventRepository.findById(event.getId()).orElseThrow();
        assertThat(updatedEvent.getAvailableSeats()).isEqualTo(4);
    }

    @Test
    @DisplayName("Booking a full event creates WAITLISTED booking without reducing seats below 0")
    void testWaitlistedBooking() throws Exception {
        Event event = createTestEvent(1);

        User user1 = createTestUser("first_seat");
        String token1 = jwtService.generateToken(user1);
        mockMvc.perform(post("/api/bookings/events/" + event.getId())
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        User user2 = createTestUser("second_waitlist");
        String token2 = jwtService.generateToken(user2);
        mockMvc.perform(post("/api/bookings/events/" + event.getId())
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITLISTED"));

        Event updatedEvent = eventRepository.findById(event.getId()).orElseThrow();
        assertThat(updatedEvent.getAvailableSeats()).isEqualTo(0);
    }

    @Test
    @DisplayName("Duplicate active booking by same user is rejected with 409 Conflict")
    void testDuplicateActiveBookingRejected() throws Exception {
        User user = createTestUser("dup_booker");
        Event event = createTestEvent(5);
        String token = jwtService.generateToken(user);

        mockMvc.perform(post("/api/bookings/events/" + event.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());

        // Competing second request by same user
        mockMvc.perform(post("/api/bookings/events/" + event.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("User cannot cancel another user's booking (403 Forbidden)")
    void testCannotCancelOthersBooking() throws Exception {
        User owner = createTestUser("owner");
        User attacker = createTestUser("attacker");
        Event event = createTestEvent(5);

        String ownerToken = jwtService.generateToken(owner);
        String attackerToken = jwtService.generateToken(attacker);

        // Owner creates booking
        mockMvc.perform(post("/api/bookings/events/" + event.getId())
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isCreated());

        Booking booking = bookingRepository.findByUserId(owner.getId()).get(0);

        // Attacker attempts cancellation
        mockMvc.perform(delete("/api/bookings/" + booking.getId())
                        .header("Authorization", "Bearer " + attackerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Cancelling CONFIRMED booking automatically promotes next WAITLISTED booking (FIFO)")
    void testCancellationPromotesWaitlist() throws Exception {
        Event event = createTestEvent(1);

        User user1 = createTestUser("seat_holder");
        User user2 = createTestUser("waitlisted_candidate");

        String token1 = jwtService.generateToken(user1);
        String token2 = jwtService.generateToken(user2);

        // user1 takes the only seat -> CONFIRMED
        mockMvc.perform(post("/api/bookings/events/" + event.getId())
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        // user2 is queued -> WAITLISTED
        mockMvc.perform(post("/api/bookings/events/" + event.getId())
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITLISTED"));

        Booking booking1 = bookingRepository.findByUserId(user1.getId()).get(0);
        Booking booking2 = bookingRepository.findByUserId(user2.getId()).get(0);

        // user1 cancels their booking
        mockMvc.perform(delete("/api/bookings/" + booking1.getId())
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // Verify booking2 is auto-promoted to CONFIRMED
        Booking refreshedBooking2 = bookingRepository.findById(booking2.getId()).orElseThrow();
        assertThat(refreshedBooking2.getStatus()).isEqualTo(BookingStatus.CONFIRMED);

        // Seat remains occupied by the promoted booking (availableSeats = 0)
        Event refreshedEvent = eventRepository.findById(event.getId()).orElseThrow();
        assertThat(refreshedEvent.getAvailableSeats()).isEqualTo(0);
    }
}
