package com.hospitality.notification.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospitality.notification.dto.NotificationRequest;
import com.hospitality.notification.dto.NotificationResponse;
import com.hospitality.notification.exception.GlobalExceptionHandler;
import com.hospitality.notification.exception.ResourceNotFoundException;
import com.hospitality.notification.security.JwtAuthenticationFilter;
import com.hospitality.notification.security.JwtUtils;
import com.hospitality.notification.security.SecurityConfig;
import com.hospitality.notification.security.UserPrincipal;
import com.hospitality.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NotificationController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private NotificationService notificationService;

    @MockBean
    private JwtUtils jwtUtils;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private UserPrincipal userAPrincipal;
    private UserPrincipal userBPrincipal;
    private UserPrincipal adminPrincipal;

    private UsernamePasswordAuthenticationToken authUserA;
    private UsernamePasswordAuthenticationToken authUserB;
    private UsernamePasswordAuthenticationToken authAdmin;

    @BeforeEach
    void setUp() throws Exception {
        doAnswer(invocation -> {
            jakarta.servlet.FilterChain chain = invocation.getArgument(2);
            chain.doFilter(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(jwtAuthenticationFilter).doFilter(any(), any(), any());

        userAPrincipal = new UserPrincipal(10L, "usera@hospitality.com", "USER");
        userBPrincipal = new UserPrincipal(20L, "userb@hospitality.com", "USER");
        adminPrincipal = new UserPrincipal(1L, "admin@hospitality.com", "ADMIN");

        authUserA = new UsernamePasswordAuthenticationToken(
                userAPrincipal, null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
        authUserB = new UsernamePasswordAuthenticationToken(
                userBPrincipal, null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
        authAdmin = new UsernamePasswordAuthenticationToken(
                adminPrincipal, null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    @DisplayName("POST /api/notifications without token (inter-service booking call) returns 201 Created")
    void testCreateNotification_InterService_Success() throws Exception {
        NotificationRequest request = new NotificationRequest(10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED");
        NotificationResponse response = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");

        when(notificationService.createNotification(any(NotificationRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationId").value(1))
                .andExpect(jsonPath("$.status").value("UNREAD"))
                .andExpect(jsonPath("$.message").value("Booking confirmed"));
    }

    @Test
    @DisplayName("POST /api/notifications with ADMIN role returns 201 Created")
    void testCreateNotification_Admin_Success() throws Exception {
        NotificationRequest request = new NotificationRequest(10L, 100L, "System alert", "SYSTEM_ALERT");
        NotificationResponse response = new NotificationResponse(2L, 10L, 100L, "System alert", "SYSTEM_ALERT", LocalDateTime.now(), "UNREAD");

        when(notificationService.createNotification(any(NotificationRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/notifications")
                        .with(authentication(authAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationId").value(2));
    }

    @Test
    @DisplayName("POST /api/notifications by regular USER returns 403 Forbidden")
    void testCreateNotification_RegularUser_Forbidden() throws Exception {
        NotificationRequest request = new NotificationRequest(10L, 100L, "User forged message", "BOOKING_CONFIRMED");

        mockMvc.perform(post("/api/notifications")
                        .with(authentication(authUserA))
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

    @Test
    @DisplayName("GET /api/notifications/user/{userId} by owner returns 200 OK")
    void testGetNotificationsByUserId_Owner_Success() throws Exception {
        NotificationResponse response = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");
        when(notificationService.getNotificationsByUserId(10L)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/notifications/user/10")
                        .with(authentication(authUserA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].notificationId").value(1))
                .andExpect(jsonPath("$[0].userId").value(10));
    }

    @Test
    @DisplayName("GET /api/notifications/user/{userId} by ADMIN returns 200 OK")
    void testGetNotificationsByUserId_Admin_Success() throws Exception {
        NotificationResponse response = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");
        when(notificationService.getNotificationsByUserId(10L)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/notifications/user/10")
                        .with(authentication(authAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(10));
    }

    @Test
    @DisplayName("GET /api/notifications/user/{userId} by non-owner USER returns 403 Forbidden")
    void testGetNotificationsByUserId_NonOwner_Forbidden() throws Exception {
        mockMvc.perform(get("/api/notifications/user/10")
                        .with(authentication(authUserB)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("You are not authorized to view another user's notifications"));
    }

    @Test
    @DisplayName("GET /api/notifications/user/{userId} without token returns 401 Unauthorized")
    void testGetNotificationsByUserId_MissingJwt_Unauthorized() throws Exception {
        mockMvc.perform(get("/api/notifications/user/10"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read by owner returns 200 OK")
    void testMarkAsRead_Owner_Success() throws Exception {
        NotificationResponse existing = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");
        NotificationResponse updated = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "READ");

        when(notificationService.getNotificationById(1L)).thenReturn(existing);
        when(notificationService.markAsRead(eq(1L))).thenReturn(updated);

        mockMvc.perform(put("/api/notifications/1/read")
                        .with(authentication(authUserA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READ"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read by ADMIN returns 200 OK")
    void testMarkAsRead_Admin_Success() throws Exception {
        NotificationResponse existing = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");
        NotificationResponse updated = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "READ");

        when(notificationService.getNotificationById(1L)).thenReturn(existing);
        when(notificationService.markAsRead(eq(1L))).thenReturn(updated);

        mockMvc.perform(put("/api/notifications/1/read")
                        .with(authentication(authAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READ"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read by non-owner USER returns 403 Forbidden")
    void testMarkAsRead_NonOwner_Forbidden() throws Exception {
        NotificationResponse existing = new NotificationResponse(1L, 10L, 100L, "Booking confirmed", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");

        when(notificationService.getNotificationById(1L)).thenReturn(existing);

        mockMvc.perform(put("/api/notifications/1/read")
                        .with(authentication(authUserB)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("You are not authorized to mark this notification as read"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read without token returns 401 Unauthorized")
    void testMarkAsRead_MissingJwt_Unauthorized() throws Exception {
        mockMvc.perform(put("/api/notifications/1/read"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("PUT /api/notifications/{id}/read when notification not found returns 404 Not Found")
    void testMarkAsRead_NotFound() throws Exception {
        when(notificationService.getNotificationById(999L))
                .thenThrow(new ResourceNotFoundException("Notification not found with id: 999"));

        mockMvc.perform(put("/api/notifications/999/read")
                        .with(authentication(authUserA)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"));
    }
}
