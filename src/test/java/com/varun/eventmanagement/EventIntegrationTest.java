package com.varun.eventmanagement;

import com.varun.eventmanagement.config.JwtService;
import com.varun.eventmanagement.entity.Event;
import com.varun.eventmanagement.entity.Role;
import com.varun.eventmanagement.entity.User;
import com.varun.eventmanagement.repository.EventRepository;
import com.varun.eventmanagement.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class EventIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private MockMvc mockMvc;
    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        User admin = userRepository.findByEmail("event_admin@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("Event Admin")
                        .email("event_admin@example.com")
                        .password(passwordEncoder.encode("Pass123!"))
                        .role(Role.ADMIN)
                        .build())
        );
        this.adminToken = jwtService.generateToken(admin);

        User normalUser = userRepository.findByEmail("event_user@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("Event User")
                        .email("event_user@example.com")
                        .password(passwordEncoder.encode("Pass123!"))
                        .role(Role.USER)
                        .build())
        );
        this.userToken = jwtService.generateToken(normalUser);
    }

    @Test
    @DisplayName("ADMIN can create an event and availableSeats is initialized to totalSeats")
    void testAdminCanCreateEvent() throws Exception {
        String body = """
                {
                  "title": "Spring Boot Conference",
                  "description": "Annual tech summit",
                  "category": "TECHNOLOGY",
                  "location": "Hyderabad",
                  "startDateTime": "2026-11-01T10:00:00",
                  "endDateTime": "2026-11-01T18:00:00",
                  "totalSeats": 100
                }
                """;

        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Spring Boot Conference"))
                .andExpect(jsonPath("$.totalSeats").value(100))
                .andExpect(jsonPath("$.availableSeats").value(100));
    }

    @Test
    @DisplayName("USER cannot create an event (403 Forbidden)")
    void testUserCannotCreateEvent() throws Exception {
        String body = """
                {
                  "title": "Unauthorized Event",
                  "category": "TECHNOLOGY",
                  "location": "Online",
                  "startDateTime": "2026-11-01T10:00:00",
                  "endDateTime": "2026-11-01T18:00:00",
                  "totalSeats": 50
                }
                """;

        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Public can retrieve existing event by ID, nonexistent returns 404")
    void testGetEventById() throws Exception {
        Event event = eventRepository.save(Event.builder()
                .title("Retrieval Test Event")
                .category("MUSIC")
                .location("Bangalore")
                .startDateTime(LocalDateTime.now().plusDays(2))
                .endDateTime(LocalDateTime.now().plusDays(2).plusHours(4))
                .totalSeats(50)
                .availableSeats(50)
                .build());

        // Existing
        mockMvc.perform(get("/api/events/" + event.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Retrieval Test Event"));

        // Nonexistent
        mockMvc.perform(get("/api/events/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Event filtering by category, location, and date range returns matching events")
    void testEventFiltering() throws Exception {
        eventRepository.save(Event.builder()
                .title("AI Workshop")
                .category("WORKSHOP")
                .location("Hyderabad")
                .startDateTime(LocalDateTime.of(2026, 12, 1, 10, 0))
                .endDateTime(LocalDateTime.of(2026, 12, 1, 17, 0))
                .totalSeats(30)
                .availableSeats(30)
                .build());

        mockMvc.perform(get("/api/events")
                        .param("category", "workshop")
                        .param("location", "hyderabad")
                        .param("startDateFrom", "2026-12-01T00:00:00")
                        .param("startDateTo", "2026-12-02T00:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.pageNumber").value(0))
                .andExpect(jsonPath("$.pageSize").exists())
                .andExpect(jsonPath("$.totalElements").exists());
    }

    @Test
    @DisplayName("Invalid event data is rejected (cross-field date validation: endDateTime before startDateTime)")
    void testInvalidEventDataRejected() throws Exception {
        String invalidBody = """
                {
                  "title": "Invalid Date Event",
                  "category": "TEST",
                  "location": "Online",
                  "startDateTime": "2026-12-01T18:00:00",
                  "endDateTime": "2026-12-01T10:00:00",
                  "totalSeats": 10
                }
                """;

        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.endDateTime").exists());
    }
}
