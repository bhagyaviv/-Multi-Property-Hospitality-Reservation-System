package com.hospitality.notification.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospitality.notification.dto.BookingConfirmationEmailRequest;
import com.hospitality.notification.dto.EmailDeliveryResponse;
import com.hospitality.notification.dto.NotificationRequest;
import com.hospitality.notification.dto.NotificationResponse;
import com.hospitality.notification.exception.GlobalExceptionHandler;
import com.hospitality.notification.exception.ResourceNotFoundException;
import com.hospitality.notification.security.JwtAuthenticationFilter;
import com.hospitality.notification.security.JwtUtils;
import com.hospitality.notification.security.SecurityConfig;
import com.hospitality.notification.service.EmailService;
import com.hospitality.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NotificationController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtils.class, GlobalExceptionHandler.class})
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtils jwtUtils;

    @MockBean
    private NotificationService notificationService;

    @MockBean
    private EmailService emailService;

    private String userAToken;
    private String userBToken;
    private String adminToken;
    private String expiredToken;
    private String tamperedToken;

    @BeforeEach
    void setUp() {
        userAToken = "Bearer " + jwtUtils.generateToken(10L, "usera@hospitality.com", "USER");
        userBToken = "Bearer " + jwtUtils.generateToken(20L, "userb@hospitality.com", "USER");
        adminToken = "Bearer " + jwtUtils.generateToken(1L, "admin@hospitality.com", "ADMIN");
        expiredToken = "Bearer " + jwtUtils.generateExpiredToken(10L, "usera@hospitality.com", "USER");
        tamperedToken = userAToken + "tamperedFakeSignature";
    }

    // -------------------------------------------------------------
    // 1. Service-to-Service Notification Creation (Booking Integration)
    // -------------------------------------------------------------

    @Test
    @DisplayName("POST /api/notifications without token (BOOKING_CONFIRMED service call) returns 201 Created")
    void testCreateNotification_BookingConfirmed_Success() throws Exception {
        NotificationRequest request = new NotificationRequest(10L, 100L, "Your booking #100 is CONFIRMED", "BOOKING_CONFIRMED");
        NotificationResponse response = new NotificationResponse(1L, 10L, 100L, "Your booking #100 is CONFIRMED", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");

        when(notificationService.createNotification(any(NotificationRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationId").value(1))
                .andExpect(jsonPath("$.type").value("BOOKING_CONFIRMED"))
                .andExpect(jsonPath("$.status").value("UNREAD"))
                .andExpect(jsonPath("$.message").value("Your booking #100 is CONFIRMED"));
    }

    @Test
    @DisplayName("POST /api/notifications without token (BOOKING_CANCELLED service call) returns 201 Created")
    void testCreateNotification_BookingCancelled_Success() throws Exception {
        NotificationRequest request = new NotificationRequest(10L, 100L, "Your booking #100 has been CANCELLED", "BOOKING_CANCELLED");
        NotificationResponse response = new NotificationResponse(2L, 10L, 100L, "Your booking #100 has been CANCELLED", "BOOKING_CANCELLED", LocalDateTime.now(), "UNREAD");

        when(notificationService.createNotification(any(NotificationRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationId").value(2))
                .andExpect(jsonPath("$.type").value("BOOKING_CANCELLED"))
                .andExpect(jsonPath("$.status").value("UNREAD"));
    }

    @Test
    @DisplayName("POST /api/notifications with ADMIN JWT returns 201 Created")
    void testCreateNotification_Admin_Success() throws Exception {
        NotificationRequest request = new NotificationRequest(10L, 100L, "Administrative alert", "SYSTEM_ALERT");
        NotificationResponse response = new NotificationResponse(3L, 10L, 100L, "Administrative alert", "SYSTEM_ALERT", LocalDateTime.now(), "UNREAD");

        when(notificationService.createNotification(any(NotificationRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/notifications")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationId").value(3));
    }

    @Test
    @DisplayName("POST /api/notifications by regular USER returns 403 Forbidden")
    void testCreateNotification_RegularUser_Forbidden() throws Exception {
        NotificationRequest request = new NotificationRequest(10L, 100L, "Forged notification attempt", "BOOKING_CONFIRMED");

        mockMvc.perform(post("/api/notifications")
                        .header("Authorization", userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("Regular users are not authorized to create notifications directly"));
    }

    @Test
    @DisplayName("POST /api/notifications returns 400 Bad Request on validation failure")
    void testCreateNotification_ValidationFailure() throws Exception {
        NotificationRequest invalidRequest = new NotificationRequest(null, null, "", "");

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Error"));
    }

    // -------------------------------------------------------------
    // 2. Notification Retrieval & Security (Valid, Missing, Tampered, Expired, Cross-User)
    // -------------------------------------------------------------

    @Test
    @DisplayName("GET /api/notifications/user/{userId} with Valid JWT by Owner returns 200 OK")
    void testGetNotificationsByUserId_ValidJwt_Owner_Success() throws Exception {
        NotificationResponse response = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");
        when(notificationService.getNotificationsByUserId(10L)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/notifications/user/10")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].notificationId").value(1))
                .andExpect(jsonPath("$[0].userId").value(10));
    }

    @Test
    @DisplayName("GET /api/notifications/user/{userId} with Valid JWT by ADMIN returns 200 OK")
    void testGetNotificationsByUserId_ValidJwt_Admin_Success() throws Exception {
        NotificationResponse response = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");
        when(notificationService.getNotificationsByUserId(10L)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/notifications/user/10")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].notificationId").value(1))
                .andExpect(jsonPath("$[0].userId").value(10));
    }

    @Test
    @DisplayName("GET /api/notifications/user/{userId} with Missing JWT returns 401 Unauthorized")
    void testGetNotificationsByUserId_MissingJwt_Unauthorized() throws Exception {
        mockMvc.perform(get("/api/notifications/user/10"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication token is missing or invalid"));
    }

    @Test
    @DisplayName("GET /api/notifications/user/{userId} with Invalid/Tampered JWT returns 401 Unauthorized")
    void testGetNotificationsByUserId_InvalidTamperedJwt_Unauthorized() throws Exception {
        mockMvc.perform(get("/api/notifications/user/10")
                        .header("Authorization", tamperedToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication token is missing or invalid"));
    }

    @Test
    @DisplayName("GET /api/notifications/user/{userId} with Expired JWT returns 401 Unauthorized")
    void testGetNotificationsByUserId_ExpiredJwt_Unauthorized() throws Exception {
        mockMvc.perform(get("/api/notifications/user/10")
                        .header("Authorization", expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication token is missing or invalid"));
    }

    @Test
    @DisplayName("GET /api/notifications/user/{userId} by Unauthorized User (User B accessing User A) returns 403 Forbidden")
    void testGetNotificationsByUserId_UnauthorizedUser_Forbidden() throws Exception {
        mockMvc.perform(get("/api/notifications/user/10")
                        .header("Authorization", userBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("You are not authorized to view another user's notifications"));
    }

    // -------------------------------------------------------------
    // 3. Mark as Read Functionality & Security
    // -------------------------------------------------------------

    @Test
    @DisplayName("PUT /api/notifications/{id}/read with Valid JWT by Owner returns 200 OK")
    void testMarkAsRead_ValidJwt_Owner_Success() throws Exception {
        NotificationResponse existing = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");
        NotificationResponse updated = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "READ");

        when(notificationService.getNotificationById(1L)).thenReturn(existing);
        when(notificationService.markAsRead(eq(1L))).thenReturn(updated);

        mockMvc.perform(put("/api/notifications/1/read")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READ"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read with Valid JWT by ADMIN returns 200 OK")
    void testMarkAsRead_ValidJwt_Admin_Success() throws Exception {
        NotificationResponse existing = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");
        NotificationResponse updated = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "READ");

        when(notificationService.getNotificationById(1L)).thenReturn(existing);
        when(notificationService.markAsRead(eq(1L))).thenReturn(updated);

        mockMvc.perform(put("/api/notifications/1/read")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READ"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read by Unauthorized User (User B modifying User A) returns 403 Forbidden")
    void testMarkAsRead_UnauthorizedUser_Forbidden() throws Exception {
        NotificationResponse existing = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");

        when(notificationService.getNotificationById(1L)).thenReturn(existing);

        mockMvc.perform(put("/api/notifications/1/read")
                        .header("Authorization", userBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("You are not authorized to mark this notification as read"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read with Missing JWT returns 401 Unauthorized")
    void testMarkAsRead_MissingJwt_Unauthorized() throws Exception {
        mockMvc.perform(put("/api/notifications/1/read"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read with Invalid/Tampered JWT returns 401 Unauthorized")
    void testMarkAsRead_InvalidTamperedJwt_Unauthorized() throws Exception {
        mockMvc.perform(put("/api/notifications/1/read")
                        .header("Authorization", tamperedToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read with Expired JWT returns 401 Unauthorized")
    void testMarkAsRead_ExpiredJwt_Unauthorized() throws Exception {
        mockMvc.perform(put("/api/notifications/1/read")
                        .header("Authorization", expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read when notification not found returns 404 Not Found")
    void testMarkAsRead_NotFound() throws Exception {
        when(notificationService.getNotificationById(999L))
                .thenThrow(new ResourceNotFoundException("Notification not found with id: 999"));

        mockMvc.perform(put("/api/notifications/999/read")
                        .header("Authorization", userAToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    @DisplayName("POST /api/notifications/email/booking-confirmation inter-service call returns 200 OK")
    void testSendBookingConfirmationEmail_InterService_Success() throws Exception {
        BookingConfirmationEmailRequest req = new BookingConfirmationEmailRequest(
                100L, 10L, "Alice", "alice@hospitality.com",
                "GrandStay Hotel", "101", "Deluxe",
                java.time.LocalDate.now().plusDays(1), java.time.LocalDate.now().plusDays(3),
                300.0, "PAID"
        );
        EmailDeliveryResponse resp = new EmailDeliveryResponse(100L, "alice@hospitality.com", true, "SENT", "Email sent");
        when(emailService.sendBookingConfirmationEmail(any(BookingConfirmationEmailRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/api/notifications/email/booking-confirmation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sent").value(true))
                .andExpect(jsonPath("$.status").value("SENT"));
    }

    @Test
    @DisplayName("POST /api/notifications/email/booking-confirmation by regular USER returns 403 Forbidden")
    void testSendBookingConfirmationEmail_RegularUser_Forbidden() throws Exception {
        BookingConfirmationEmailRequest req = new BookingConfirmationEmailRequest(
                100L, 10L, "Alice", "alice@hospitality.com",
                "GrandStay Hotel", "101", "Deluxe",
                java.time.LocalDate.now().plusDays(1), java.time.LocalDate.now().plusDays(3),
                300.0, "PAID"
        );

        mockMvc.perform(post("/api/notifications/email/booking-confirmation")
                        .header("Authorization", userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }
}
