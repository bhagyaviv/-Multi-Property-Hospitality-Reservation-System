package com.hospitality.booking.security;

import com.hospitality.booking.controller.BookingController;
import com.hospitality.booking.dto.BookingResponse;
import com.hospitality.booking.service.BookingService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BookingController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtils.class})
@TestPropertySource(properties = {
        "jwt.secret=HospitalityManagementSecretKeyWith256BitsMinimumForSecurityAuthenticationKey12345"
})
class BookingJwtAuthenticationFilterTest {

    private static final String SECRET = "HospitalityManagementSecretKeyWith256BitsMinimumForSecurityAuthenticationKey12345";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BookingService bookingService;

    private String token(Long userId, String role, long offsetMs) {
        return Jwts.builder()
                .setSubject("guest@grandstay.com")
                .claim("userId", userId)
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + offsetMs))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void rejectsMissingExpiredAndTamperedJwtAndEnforcesOwnershipAndAdminRole() throws Exception {
        String validUser = token(10L, "USER", 3600_000L);
        String validAdmin = token(1L, "ADMIN", 3600_000L);
        String expired = token(10L, "USER", -3600_000L);

        mockMvc.perform(get("/api/bookings/user/10"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/bookings/user/10")
                        .header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/bookings/user/10")
                        .header("Authorization", "Bearer " + validUser + "tampered"))
                .andExpect(status().isUnauthorized());

        BookingResponse sample = new BookingResponse(100L, 10L, 101L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), LocalDateTime.now(), "CONFIRMED");
        when(bookingService.getBookingsByUserId(10L)).thenReturn(List.of(sample));
        when(bookingService.getAllBookings()).thenReturn(List.of(sample));

        mockMvc.perform(get("/api/bookings/user/10")
                        .header("Authorization", "Bearer " + validUser))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookings/user/99")
                        .header("Authorization", "Bearer " + validUser))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/bookings")
                        .header("Authorization", "Bearer " + validUser))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/bookings")
                        .header("Authorization", "Bearer " + validAdmin))
                .andExpect(status().isOk());
    }
}
