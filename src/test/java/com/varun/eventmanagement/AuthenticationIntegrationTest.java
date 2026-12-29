package com.varun.eventmanagement;

import com.varun.eventmanagement.config.JwtService;
import com.varun.eventmanagement.dto.LoginRequest;
import com.varun.eventmanagement.dto.RegisterRequest;
import com.varun.eventmanagement.entity.Role;
import com.varun.eventmanagement.entity.User;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class AuthenticationIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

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

    @Test
    @DisplayName("Successful registration creates USER with hashed password and returns JWT")
    void testSuccessfulRegistration() throws Exception {
        String email = "alice_" + System.currentTimeMillis() + "@example.com";
        String body = String.format("{\"name\":\"Alice\",\"email\":\"%s\",\"password\":\"StrongPass123!\"}", email);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.password").doesNotExist());

        User user = userRepository.findByEmail(email).orElseThrow();
        assertThat(user.getRole()).isEqualTo(Role.USER);
        assertThat(passwordEncoder.matches("StrongPass123!", user.getPassword())).isTrue();
        assertThat(user.getPassword()).doesNotContain("StrongPass123!"); // Hashed
    }

    @Test
    @DisplayName("Duplicate email registration is rejected with 409 Conflict")
    void testDuplicateEmailRegistration() throws Exception {
        String email = "duplicate_" + System.currentTimeMillis() + "@example.com";
        String body = String.format("{\"name\":\"Duplicate User\",\"email\":\"%s\",\"password\":\"StrongPass123!\"}", email);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    @DisplayName("Registration rejects weak password with 400 Bad Request")
    void testWeakPasswordRegistration() throws Exception {
        String body = "{\"name\":\"Bob\",\"email\":\"bob@example.com\",\"password\":\"weak\"}";

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    @DisplayName("Successful login returns JWT token and safe user details")
    void testSuccessfulLogin() throws Exception {
        String email = "login_test_" + System.currentTimeMillis() + "@example.com";
        User user = User.builder()
                .name("Login User")
                .email(email)
                .password(passwordEncoder.encode("SecretPass123!"))
                .role(Role.USER)
                .build();
        userRepository.save(user);

        String body = String.format("{\"email\":\"%s\",\"password\":\"SecretPass123!\"}", email);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("USER"));
    }

    @Test
    @DisplayName("Invalid login credentials returns 401 Unauthorized")
    void testInvalidLoginCredentials() throws Exception {
        String body = "{\"email\":\"nonexistent@example.com\",\"password\":\"WrongPassword123!\"}";

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("USER role is denied access to ADMIN-only endpoint (403 Forbidden)")
    void testUserDeniedAdminEndpoint() throws Exception {
        String email = "user_role_" + System.currentTimeMillis() + "@example.com";
        User user = User.builder()
                .name("Normal User")
                .email(email)
                .password(passwordEncoder.encode("Pass123!"))
                .role(Role.USER)
                .build();
        userRepository.save(user);
        String token = jwtService.generateToken(user);

        mockMvc.perform(get("/api/bookings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("ADMIN role is granted access to ADMIN-only endpoint")
    void testAdminGrantedAdminEndpoint() throws Exception {
        String email = "admin_role_" + System.currentTimeMillis() + "@example.com";
        User admin = User.builder()
                .name("Admin User")
                .email(email)
                .password(passwordEncoder.encode("Pass123!"))
                .role(Role.ADMIN)
                .build();
        userRepository.save(admin);
        String token = jwtService.generateToken(admin);

        mockMvc.perform(get("/api/bookings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Invalid or malformed JWT token is rejected with 401 Unauthorized")
    void testInvalidJwtRejected() throws Exception {
        mockMvc.perform(get("/api/bookings/me")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }
}
