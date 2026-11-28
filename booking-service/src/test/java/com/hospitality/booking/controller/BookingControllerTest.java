package com.hospitality.booking.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospitality.booking.dto.BookingRequest;
import com.hospitality.booking.dto.BookingResponse;
import com.hospitality.booking.dto.PaymentRequest;
import com.hospitality.booking.exception.GlobalExceptionHandler;
import com.hospitality.booking.exception.PaymentExpiredException;
import com.hospitality.booking.exception.PaymentFailedException;
import com.hospitality.booking.security.JwtAuthenticationFilter;
import com.hospitality.booking.security.JwtUtils;
import com.hospitality.booking.security.SecurityConfig;
import com.hospitality.booking.security.UserPrincipal;
import com.hospitality.booking.service.BookingService;
import jakarta.servlet.FilterChain;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = BookingController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class BookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private BookingService bookingService;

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
    @DisplayName("GET /api/bookings by regular USER should return 403 Forbidden")
    void testGetAllBookings_User_Forbidden() throws Exception {
        mockMvc.perform(get("/api/bookings")
                        .with(authentication(authUserA)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/bookings by ADMIN should return 200 OK")
    void testGetAllBookings_Admin_Success() throws Exception {
        BookingResponse b = new BookingResponse(1L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "CONFIRMED");
        when(bookingService.getAllBookings()).thenReturn(List.of(b));

        mockMvc.perform(get("/api/bookings")
                        .with(authentication(authAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("GET /api/bookings/{id} by owner should return 200 OK")
    void testGetBookingById_Owner_Success() throws Exception {
        BookingResponse b = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "CONFIRMED");
        when(bookingService.getBookingById(100L)).thenReturn(b);

        mockMvc.perform(get("/api/bookings/100")
                        .with(authentication(authUserA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(100));
    }

    @Test
    @DisplayName("GET /api/bookings/{id} by non-owner USER should return 403 Forbidden")
    void testGetBookingById_NonOwner_Forbidden() throws Exception {
        BookingResponse b = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "CONFIRMED");
        when(bookingService.getBookingById(100L)).thenReturn(b);

        // User B (id 20) attempts to access User A's (id 10) booking
        mockMvc.perform(get("/api/bookings/100")
                        .with(authentication(authUserB)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You are not authorized to view this booking"));
    }

    @Test
    @DisplayName("GET /api/bookings/user/{userId} by non-owner should return 403 Forbidden")
    void testGetBookingsByUserId_NonOwner_Forbidden() throws Exception {
        // User B attempts to access /api/bookings/user/10
        mockMvc.perform(get("/api/bookings/user/10")
                        .with(authentication(authUserB)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You are not authorized to view another user's bookings"));
    }

    @Test
    @DisplayName("POST /api/bookings by USER attempting to book for another userId should return 403 Forbidden")
    void testCreateBooking_ImpersonationAttempt_Forbidden() throws Exception {
        BookingRequest request = new BookingRequest();
        request.setUserId(99L); // Malicious payload attempting to book for user 99
        request.setRoomId(101L);
        request.setCheckInDate(LocalDate.now().plusDays(2));
        request.setCheckOutDate(LocalDate.now().plusDays(4));

        mockMvc.perform(post("/api/bookings")
                        .with(authentication(authUserA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You cannot create a booking on behalf of another user"));
    }

    @Test
    @DisplayName("POST /api/bookings by USER for own account should return 201 Created")
    void testCreateBooking_OwnAccount_Success() throws Exception {
        BookingRequest request = new BookingRequest();
        request.setUserId(10L);
        request.setRoomId(101L);
        request.setCheckInDate(LocalDate.now().plusDays(2));
        request.setCheckOutDate(LocalDate.now().plusDays(4));

        BookingResponse created = new BookingResponse(105L, 10L, 101L, request.getCheckInDate(), request.getCheckOutDate(), LocalDateTime.now(), "CONFIRMED");
        when(bookingService.createBooking(any(BookingRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/bookings")
                        .with(authentication(authUserA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingId").value(105))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    @DisplayName("PUT /api/bookings/{id}/cancel by non-owner should return 403 Forbidden")
    void testCancelBooking_NonOwner_Forbidden() throws Exception {
        BookingResponse existing = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "CONFIRMED");
        when(bookingService.getBookingById(100L)).thenReturn(existing);

        // User B attempts to cancel User A's booking
        mockMvc.perform(put("/api/bookings/100/cancel")
                        .with(authentication(authUserB)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You are not authorized to cancel this booking"));
    }

    @Test
    @DisplayName("PUT /api/bookings/{id}/cancel by owner should return 200 OK")
    void testCancelBooking_Owner_Success() throws Exception {
        BookingResponse existing = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "CONFIRMED");
        BookingResponse cancelled = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "CANCELLED");

        when(bookingService.getBookingById(100L)).thenReturn(existing);
        when(bookingService.cancelBooking(100L)).thenReturn(cancelled);

        mockMvc.perform(put("/api/bookings/100/cancel")
                        .with(authentication(authUserA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("POST /api/bookings/{id}/pay by owner returns 200 OK with CONFIRMED and PAID")
    void testProcessPayment_Owner_Success() throws Exception {
        BookingResponse existing = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "PENDING_PAYMENT");
        BookingResponse confirmed = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "CONFIRMED");
        confirmed.setPaymentStatus("PAID");
        confirmed.setEmailSent(true);
        confirmed.setEmailStatus("SENT");

        when(bookingService.getBookingById(100L)).thenReturn(existing);
        when(bookingService.processPayment(eq(100L), any(), any())).thenReturn(confirmed);

        mockMvc.perform(post("/api/bookings/100/pay")
                        .with(authentication(authUserA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(false, "SIMULATED_CARD"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.emailSent").value(true));
    }

    @Test
    @DisplayName("POST /api/bookings/{id}/pay by non-owner returns 403 Forbidden")
    void testProcessPayment_NonOwner_Forbidden() throws Exception {
        BookingResponse existing = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "PENDING_PAYMENT");
        when(bookingService.getBookingById(100L)).thenReturn(existing);

        mockMvc.perform(post("/api/bookings/100/pay")
                        .with(authentication(authUserB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(false, "SIMULATED_CARD"))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/bookings/{id}/pay when expired returns 410 Gone")
    void testProcessPayment_Expired_Returns410() throws Exception {
        BookingResponse existing = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "PENDING_PAYMENT");
        when(bookingService.getBookingById(100L)).thenReturn(existing);
        when(bookingService.processPayment(eq(100L), any(), any()))
                .thenThrow(new PaymentExpiredException("Payment deadline has passed"));

        mockMvc.perform(post("/api/bookings/100/pay")
                        .with(authentication(authUserA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(false, "SIMULATED_CARD"))))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.error").value("Payment Expired"));
    }

    @Test
    @DisplayName("POST /api/bookings/{id}/pay when simulated failure returns 402 Payment Required")
    void testProcessPayment_SimulatedFailure_Returns402() throws Exception {
        BookingResponse existing = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "PENDING_PAYMENT");
        when(bookingService.getBookingById(100L)).thenReturn(existing);
        when(bookingService.processPayment(eq(100L), any(), any()))
                .thenThrow(new PaymentFailedException("Simulated payment failed"));

        mockMvc.perform(post("/api/bookings/100/pay")
                        .with(authentication(authUserA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(true, "SIMULATED_CARD"))))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.error").value("Payment Failed"));
    }

    @Test
    @DisplayName("POST /api/bookings/{id}/pay without JWT returns 401 Unauthorized")
    void testProcessPayment_MissingJwt_Unauthorized() throws Exception {
        mockMvc.perform(post("/api/bookings/100/pay")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(false, "SIMULATED_CARD"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("GET /api/bookings/availability and POST /api/bookings/availability/batch return availability")
    void testAvailabilityEndpoints() throws Exception {
        LocalDate checkIn = LocalDate.now().plusDays(5);
        LocalDate checkOut = LocalDate.now().plusDays(7);

        when(bookingService.isRoomAvailableForDates(101L, checkIn, checkOut)).thenReturn(true);
        when(bookingService.checkBatchAvailability(java.util.List.of(101L, 102L), checkIn, checkOut))
                .thenReturn(java.util.Map.of(101L, true, 102L, false));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/bookings/availability")
                        .param("roomId", "101")
                        .param("checkInDate", checkIn.toString())
                        .param("checkOutDate", checkOut.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        com.hospitality.booking.dto.AvailabilityBatchRequest batchReq =
                new com.hospitality.booking.dto.AvailabilityBatchRequest();
        batchReq.setRoomIds(java.util.List.of(101L, 102L));
        batchReq.setCheckInDate(checkIn);
        batchReq.setCheckOutDate(checkOut);

        mockMvc.perform(post("/api/bookings/availability/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(batchReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.101").value(true))
                .andExpect(jsonPath("$.102").value(false));
    }
}
