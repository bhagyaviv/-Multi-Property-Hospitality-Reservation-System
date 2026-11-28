package com.hospitality.booking.service;

import com.hospitality.booking.dto.*;
import com.hospitality.booking.entity.Booking;
import com.hospitality.booking.exception.*;
import com.hospitality.booking.repository.BookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private BookingService bookingService;

    private RoomDTO sampleRoom;

    @BeforeEach
    void setUp() {
        sampleRoom = new RoomDTO(101L, 1L, "101", "Deluxe Suite", 150.0, 2, "AVAILABLE");
    }

    @Test
    @DisplayName("Should create a PENDING_PAYMENT booking with deadline and total amount for valid future dates")
    void testCreateBooking_Success() {
        LocalDate checkIn = LocalDate.now().plusDays(2);
        LocalDate checkOut = LocalDate.now().plusDays(5);

        BookingRequest request = new BookingRequest();
        request.setUserId(1L);
        request.setRoomId(101L);
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);

        when(restTemplate.getForObject("http://room-service/api/rooms/101", RoomDTO.class)).thenReturn(sampleRoom);
        when(bookingRepository.countOverlappingBookings(101L, checkIn, checkOut)).thenReturn(0L);

        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> {
            Booking b = invocation.getArgument(0);
            b.setBookingId(50L);
            b.setBookingDate(LocalDateTime.now());
            return b;
        });

        BookingResponse response = bookingService.createBooking(request);

        assertNotNull(response);
        assertEquals(50L, response.getBookingId());
        assertEquals("PENDING_PAYMENT", response.getStatus());
        assertEquals("PENDING", response.getPaymentStatus());
        assertNotNull(response.getPaymentDeadline());
        assertEquals(450.0, response.getTotalAmount());
        assertEquals(101L, response.getRoomId());
        assertEquals(1L, response.getUserId());
        verify(bookingRepository, times(1)).save(any(Booking.class));
    }

    @Test
    @DisplayName("Should confirm booking and dispatch confirmation email on successful payment")
    void testProcessPayment_Success() {
        Booking pending = new Booking();
        pending.setBookingId(50L);
        pending.setUserId(1L);
        pending.setRoomId(101L);
        pending.setCheckInDate(LocalDate.now().plusDays(1));
        pending.setCheckOutDate(LocalDate.now().plusDays(3));
        pending.setStatus("PENDING_PAYMENT");
        pending.setPaymentStatus("PENDING");
        pending.setPaymentDeadline(LocalDateTime.now().plusMinutes(2));
        pending.setTotalAmount(300.0);
        pending.setEmailSent(false);

        when(bookingRepository.findById(50L)).thenReturn(Optional.of(pending));
        when(restTemplate.getForObject("http://room-service/api/rooms/101", RoomDTO.class)).thenReturn(sampleRoom);

        PropertyDTO prop = new PropertyDTO();
        prop.setPropertyId(1L);
        prop.setName("GrandStay Downtown");
        when(restTemplate.getForObject("http://property-service/api/properties/1", PropertyDTO.class)).thenReturn(prop);

        UserDTO user = new UserDTO(1L, "Alice Guest", "alice@hospitality.com", "USER");
        when(restTemplate.exchange(eq("http://user-service/api/users/1"), eq(HttpMethod.GET), any(HttpEntity.class), eq(UserDTO.class)))
                .thenReturn(ResponseEntity.ok(user));

        EmailDeliveryResponseDTO emailResp = new EmailDeliveryResponseDTO(50L, "alice@hospitality.com", true, "SENT", "Email sent");
        when(restTemplate.postForObject(eq("http://notification-service/api/notifications/email/booking-confirmation"),
                any(BookingConfirmationEmailDTO.class), eq(EmailDeliveryResponseDTO.class)))
                .thenReturn(emailResp);

        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse resp = bookingService.processPayment(50L, new PaymentRequest(false, "SIMULATED_CARD"), "Bearer tok");

        assertEquals("CONFIRMED", resp.getStatus());
        assertEquals("PAID", resp.getPaymentStatus());
        assertTrue(resp.getEmailSent());
        assertEquals("SENT", resp.getEmailStatus());
        assertEquals("alice@hospitality.com", resp.getEmailRecipient());
    }

    @Test
    @DisplayName("Should mark paymentStatus FAILED and throw PaymentFailedException on simulated failure")
    void testProcessPayment_SimulatedFailure() {
        Booking pending = new Booking();
        pending.setBookingId(51L);
        pending.setUserId(1L);
        pending.setRoomId(101L);
        pending.setCheckInDate(LocalDate.now().plusDays(1));
        pending.setCheckOutDate(LocalDate.now().plusDays(3));
        pending.setStatus("PENDING_PAYMENT");
        pending.setPaymentStatus("PENDING");
        pending.setPaymentDeadline(LocalDateTime.now().plusMinutes(2));

        when(bookingRepository.findById(51L)).thenReturn(Optional.of(pending));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(PaymentFailedException.class,
                () -> bookingService.processPayment(51L, new PaymentRequest(true, "SIMULATED_CARD"), null));

        assertEquals("PENDING_PAYMENT", pending.getStatus());
        assertEquals("FAILED", pending.getPaymentStatus());
    }

    @Test
    @DisplayName("Should expire booking, release room availability, and throw PaymentExpiredException when deadline passed")
    void testProcessPayment_ExpiredDeadline() {
        Booking expired = new Booking();
        expired.setBookingId(52L);
        expired.setUserId(1L);
        expired.setRoomId(101L);
        expired.setCheckInDate(LocalDate.now());
        expired.setCheckOutDate(LocalDate.now().plusDays(2));
        expired.setStatus("PENDING_PAYMENT");
        expired.setPaymentStatus("PENDING");
        expired.setPaymentDeadline(LocalDateTime.now().minusSeconds(10));

        when(bookingRepository.findById(52L)).thenReturn(Optional.of(expired));
        when(bookingRepository.countOverlappingBookings(eq(101L), any(), any())).thenReturn(0L);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(PaymentExpiredException.class,
                () -> bookingService.processPayment(52L, new PaymentRequest(false, "SIMULATED_CARD"), null));

        assertEquals("EXPIRED", expired.getStatus());
        assertEquals("EXPIRED", expired.getPaymentStatus());
        verify(restTemplate).put(eq("http://room-service/api/rooms/101/availability?status=AVAILABLE"), isNull());
    }

    @Test
    @DisplayName("Should keep booking CONFIRMED even if confirmation email delivery fails")
    void testProcessPayment_EmailFailureDoesNotFailBooking() {
        Booking pending = new Booking();
        pending.setBookingId(53L);
        pending.setUserId(1L);
        pending.setRoomId(101L);
        pending.setCheckInDate(LocalDate.now().plusDays(1));
        pending.setCheckOutDate(LocalDate.now().plusDays(2));
        pending.setStatus("PENDING_PAYMENT");
        pending.setPaymentStatus("PENDING");
        pending.setPaymentDeadline(LocalDateTime.now().plusMinutes(2));
        pending.setTotalAmount(150.0);
        pending.setEmailSent(false);

        when(bookingRepository.findById(53L)).thenReturn(Optional.of(pending));
        when(restTemplate.getForObject("http://room-service/api/rooms/101", RoomDTO.class)).thenReturn(sampleRoom);
        UserDTO user = new UserDTO(1L, "Alice Guest", "alice@hospitality.com", "USER");
        when(restTemplate.exchange(eq("http://user-service/api/users/1"), eq(HttpMethod.GET), any(HttpEntity.class), eq(UserDTO.class)))
                .thenReturn(ResponseEntity.ok(user));
        when(restTemplate.postForObject(eq("http://notification-service/api/notifications/email/booking-confirmation"),
                any(BookingConfirmationEmailDTO.class), eq(EmailDeliveryResponseDTO.class)))
                .thenThrow(new ResourceAccessException("SMTP timeout"));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse resp = bookingService.processPayment(53L, new PaymentRequest(false, "SIMULATED_CARD"), "Bearer tok");

        assertEquals("CONFIRMED", resp.getStatus());
        assertEquals("PAID", resp.getPaymentStatus());
        assertFalse(resp.getEmailSent());
        assertEquals("FAILED", resp.getEmailStatus());
        assertEquals("alice@hospitality.com", resp.getEmailRecipient());
    }

    @Test
    @DisplayName("Should send confirmation emails to each authenticated user's own registered email address")
    void testProcessPayment_TwoDifferentUsersReceiveRespectiveEmails() {
        Booking bookingA = new Booking();
        bookingA.setBookingId(60L);
        bookingA.setUserId(10L);
        bookingA.setRoomId(101L);
        bookingA.setCheckInDate(LocalDate.now().plusDays(1));
        bookingA.setCheckOutDate(LocalDate.now().plusDays(2));
        bookingA.setStatus("PENDING_PAYMENT");
        bookingA.setPaymentStatus("PENDING");
        bookingA.setPaymentDeadline(LocalDateTime.now().plusMinutes(2));
        bookingA.setTotalAmount(150.0);
        bookingA.setEmailSent(false);

        Booking bookingB = new Booking();
        bookingB.setBookingId(61L);
        bookingB.setUserId(20L);
        bookingB.setRoomId(101L);
        bookingB.setCheckInDate(LocalDate.now().plusDays(4));
        bookingB.setCheckOutDate(LocalDate.now().plusDays(5));
        bookingB.setStatus("PENDING_PAYMENT");
        bookingB.setPaymentStatus("PENDING");
        bookingB.setPaymentDeadline(LocalDateTime.now().plusMinutes(2));
        bookingB.setTotalAmount(150.0);
        bookingB.setEmailSent(false);

        when(bookingRepository.findById(60L)).thenReturn(Optional.of(bookingA));
        when(bookingRepository.findById(61L)).thenReturn(Optional.of(bookingB));
        when(restTemplate.getForObject("http://room-service/api/rooms/101", RoomDTO.class)).thenReturn(sampleRoom);

        UserDTO userA = new UserDTO(10L, "User Alpha", "alpha.guest@gmail.com", "USER");
        UserDTO userB = new UserDTO(20L, "User Beta", "beta.guest@gmail.com", "USER");
        when(restTemplate.exchange(eq("http://user-service/api/users/10"), eq(HttpMethod.GET), any(HttpEntity.class), eq(UserDTO.class)))
                .thenReturn(ResponseEntity.ok(userA));
        when(restTemplate.exchange(eq("http://user-service/api/users/20"), eq(HttpMethod.GET), any(HttpEntity.class), eq(UserDTO.class)))
                .thenReturn(ResponseEntity.ok(userB));

        when(restTemplate.postForObject(eq("http://notification-service/api/notifications/email/booking-confirmation"),
                any(BookingConfirmationEmailDTO.class), eq(EmailDeliveryResponseDTO.class)))
                .thenAnswer(inv -> {
                    BookingConfirmationEmailDTO dto = inv.getArgument(1);
                    return new EmailDeliveryResponseDTO(dto.getBookingId(), dto.getRecipientEmail(), true, "SENT", "Sent");
                });
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse respA = bookingService.processPayment(60L, new PaymentRequest(false, "SIMULATED_CARD"), "Bearer tokA");
        BookingResponse respB = bookingService.processPayment(61L, new PaymentRequest(false, "SIMULATED_CARD"), "Bearer tokB");

        assertEquals("alpha.guest@gmail.com", respA.getEmailRecipient());
        assertTrue(respA.getEmailSent());
        assertEquals("beta.guest@gmail.com", respB.getEmailRecipient());
        assertTrue(respB.getEmailSent());
    }

    @Test
    @DisplayName("Should prevent duplicate confirmation emails when payment endpoint is retried on an already PAID booking")
    void testProcessPayment_DuplicateEmailPrevented() {
        Booking alreadyConfirmed = new Booking();
        alreadyConfirmed.setBookingId(54L);
        alreadyConfirmed.setUserId(1L);
        alreadyConfirmed.setRoomId(101L);
        alreadyConfirmed.setStatus("CONFIRMED");
        alreadyConfirmed.setPaymentStatus("PAID");
        alreadyConfirmed.setEmailSent(true);
        alreadyConfirmed.setEmailStatus("SENT");

        when(bookingRepository.findById(54L)).thenReturn(Optional.of(alreadyConfirmed));

        BookingResponse resp = bookingService.processPayment(54L, new PaymentRequest(false, "SIMULATED_CARD"), null);

        assertEquals("CONFIRMED", resp.getStatus());
        verify(restTemplate, never()).postForObject(
                eq("http://notification-service/api/notifications/email/booking-confirmation"),
                any(), any());
    }

    @Test
    @DisplayName("Should throw InvalidBookingDatesException when check-out date is before or equal to check-in")
    void testCreateBooking_InvalidDateRange_ThrowsException() {
        LocalDate checkIn = LocalDate.now().plusDays(5);
        LocalDate checkOut = LocalDate.now().plusDays(2);

        BookingRequest request = new BookingRequest();
        request.setUserId(1L);
        request.setRoomId(101L);
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);

        assertThrows(InvalidBookingDatesException.class, () -> bookingService.createBooking(request));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("Should throw InvalidBookingDatesException when check-in date is in the past")
    void testCreateBooking_PastCheckIn_ThrowsException() {
        LocalDate checkIn = LocalDate.now().minusDays(1);
        LocalDate checkOut = LocalDate.now().plusDays(2);

        BookingRequest request = new BookingRequest();
        request.setUserId(1L);
        request.setRoomId(101L);
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);

        assertThrows(InvalidBookingDatesException.class, () -> bookingService.createBooking(request));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("Should reject overlapping confirmed reservation with RoomAlreadyBookedException")
    void testCreateBooking_OverlappingDates_ThrowsRoomAlreadyBookedException() {
        LocalDate checkIn = LocalDate.now().plusDays(3);
        LocalDate checkOut = LocalDate.now().plusDays(6);

        BookingRequest request = new BookingRequest();
        request.setUserId(2L);
        request.setRoomId(101L);
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);

        when(restTemplate.getForObject("http://room-service/api/rooms/101", RoomDTO.class)).thenReturn(sampleRoom);
        when(bookingRepository.countOverlappingBookings(101L, checkIn, checkOut)).thenReturn(1L);

        assertThrows(RoomAlreadyBookedException.class, () -> bookingService.createBooking(request));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("Adjacent reservations (back-to-back check-out and check-in on same day) should succeed")
    void testCreateBooking_AdjacentReservations_Success() {
        // Booking 1 check-out is day 4. Booking 2 check-in is day 4.
        LocalDate checkIn = LocalDate.now().plusDays(4);
        LocalDate checkOut = LocalDate.now().plusDays(7);

        BookingRequest request = new BookingRequest();
        request.setUserId(3L);
        request.setRoomId(101L);
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);

        when(restTemplate.getForObject("http://room-service/api/rooms/101", RoomDTO.class)).thenReturn(sampleRoom);
        // Overlap count is 0 because day 4 < day 4 is false
        when(bookingRepository.countOverlappingBookings(101L, checkIn, checkOut)).thenReturn(0L);

        Booking saved = new Booking();
        saved.setBookingId(51L);
        saved.setStatus("CONFIRMED");
        saved.setCheckInDate(checkIn);
        saved.setCheckOutDate(checkOut);
        when(bookingRepository.save(any(Booking.class))).thenReturn(saved);

        BookingResponse response = bookingService.createBooking(request);
        assertNotNull(response);
        assertEquals("CONFIRMED", response.getStatus());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when room does not exist in room-service")
    void testCreateBooking_RoomNotFoundInDownstream_ThrowsException() {
        LocalDate checkIn = LocalDate.now().plusDays(1);
        LocalDate checkOut = LocalDate.now().plusDays(3);

        BookingRequest request = new BookingRequest();
        request.setUserId(1L);
        request.setRoomId(999L);
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);

        when(restTemplate.getForObject("http://room-service/api/rooms/999", RoomDTO.class))
                .thenThrow(new HttpClientErrorException(HttpStatus.NOT_FOUND));

        assertThrows(ResourceNotFoundException.class, () -> bookingService.createBooking(request));
    }

    @Test
    @DisplayName("Should throw 503 SERVICE_UNAVAILABLE when room-service is down or timed out")
    void testCreateBooking_RoomServiceUnreachable_Throws503() {
        LocalDate checkIn = LocalDate.now().plusDays(1);
        LocalDate checkOut = LocalDate.now().plusDays(3);

        BookingRequest request = new BookingRequest();
        request.setUserId(1L);
        request.setRoomId(101L);
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);

        when(restTemplate.getForObject("http://room-service/api/rooms/101", RoomDTO.class))
                .thenThrow(new ResourceAccessException("Connection refused: connect"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> bookingService.createBooking(request));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        assertTrue(ex.getReason().contains("unreachable"));
    }

    @Test
    @DisplayName("Should cancel confirmed booking, transition status to CANCELLED, and release room")
    void testCancelBooking_Success() {
        Booking existing = new Booking();
        existing.setBookingId(10L);
        existing.setUserId(1L);
        existing.setRoomId(101L);
        existing.setStatus("CONFIRMED");
        existing.setCheckInDate(LocalDate.now().plusDays(2));
        existing.setCheckOutDate(LocalDate.now().plusDays(4));

        when(bookingRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(i -> i.getArgument(0));

        BookingResponse cancelled = bookingService.cancelBooking(10L);

        assertEquals("CANCELLED", cancelled.getStatus());
        verify(bookingRepository, times(1)).save(existing);
        verify(restTemplate, times(1)).put(eq("http://room-service/api/rooms/101/availability?status=AVAILABLE"), isNull());
    }

    @Test
    @DisplayName("Cancelling an already CANCELLED booking should throw IllegalStateException")
    void testCancelBooking_AlreadyCancelled_ThrowsException() {
        Booking existing = new Booking();
        existing.setBookingId(10L);
        existing.setStatus("CANCELLED");

        when(bookingRepository.findById(10L)).thenReturn(Optional.of(existing));

        assertThrows(IllegalStateException.class, () -> bookingService.cancelBooking(10L));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("Should retrieve bookings by user ID")
    void testGetBookingsByUserId() {
        Booking b = new Booking();
        b.setBookingId(1L);
        b.setUserId(10L);
        b.setStatus("CONFIRMED");
        b.setCheckInDate(LocalDate.now().plusDays(1));
        b.setCheckOutDate(LocalDate.now().plusDays(3));

        when(bookingRepository.findByUserIdOrderByBookingDateDesc(10L)).thenReturn(List.of(b));

        List<BookingResponse> list = bookingService.getBookingsByUserId(10L);
        assertEquals(1, list.size());
        assertEquals(10L, list.get(0).getUserId());
    }

    @Test
    @DisplayName("Scheduled expireOverdueBookings marks overdue PENDING_PAYMENT as EXPIRED, releases room, and notifies user")
    void testExpireOverdueBookings_ReleasesRoomAndNotifies() {
        Booking overdue = new Booking();
        overdue.setBookingId(70L);
        overdue.setUserId(10L);
        overdue.setRoomId(101L);
        overdue.setCheckInDate(LocalDate.now());
        overdue.setCheckOutDate(LocalDate.now().plusDays(2));
        overdue.setStatus("PENDING_PAYMENT");
        overdue.setPaymentStatus("PENDING");
        overdue.setPaymentDeadline(LocalDateTime.now().minusMinutes(1));

        when(bookingRepository.findByStatusAndPaymentDeadlineBefore(eq("PENDING_PAYMENT"), any(LocalDateTime.class)))
                .thenReturn(List.of(overdue));
        when(bookingRepository.findById(70L)).thenReturn(Optional.of(overdue));
        when(bookingRepository.countOverlappingBookings(eq(101L), any(), any())).thenReturn(0L);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.expireOverdueBookings();

        assertEquals("EXPIRED", overdue.getStatus());
        assertEquals("EXPIRED", overdue.getPaymentStatus());
        verify(restTemplate).put(eq("http://room-service/api/rooms/101/availability?status=AVAILABLE"), isNull());
        verify(restTemplate).postForObject(eq("http://notification-service/api/notifications"), any(), eq(Object.class));
    }

    @Test
    @DisplayName("Concurrent booking requests for same room/dates allow only one reservation under per-room lock")
    void testConcurrentBookings_OnlyOneSucceeds() throws Exception {
        LocalDate checkIn = LocalDate.now().plusDays(3);
        LocalDate checkOut = LocalDate.now().plusDays(5);

        when(restTemplate.getForObject("http://room-service/api/rooms/101", RoomDTO.class)).thenReturn(sampleRoom);
        java.util.concurrent.atomic.AtomicInteger overlapChecks = new java.util.concurrent.atomic.AtomicInteger(0);
        when(bookingRepository.countOverlappingBookings(101L, checkIn, checkOut))
                .thenAnswer(inv -> overlapChecks.getAndIncrement() == 0 ? 0L : 1L);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            b.setBookingId(80L);
            return b;
        });

        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        java.util.concurrent.CountDownLatch startGate = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger successCount = new java.util.concurrent.atomic.AtomicInteger(0);
        java.util.concurrent.atomic.AtomicInteger conflictCount = new java.util.concurrent.atomic.AtomicInteger(0);

        Runnable task = () -> {
            try {
                startGate.await();
                BookingRequest req = new BookingRequest();
                req.setUserId(1L);
                req.setRoomId(101L);
                req.setCheckInDate(checkIn);
                req.setCheckOutDate(checkOut);
                bookingService.createBooking(req);
                successCount.incrementAndGet();
            } catch (RoomAlreadyBookedException e) {
                conflictCount.incrementAndGet();
            } catch (Exception ignored) {
            }
        };

        java.util.concurrent.Future<?> f1 = pool.submit(task);
        java.util.concurrent.Future<?> f2 = pool.submit(task);
        startGate.countDown();
        f1.get();
        f2.get();
        pool.shutdown();

        assertEquals(1, successCount.get());
        assertEquals(1, conflictCount.get());
    }

    @Test
    @DisplayName("Should check batch room availability for date range accurately")
    void testCheckBatchAvailability() {
        LocalDate checkIn = LocalDate.now().plusDays(10);
        LocalDate checkOut = LocalDate.now().plusDays(12);

        when(bookingRepository.countOverlappingBookings(101L, checkIn, checkOut)).thenReturn(0L);
        when(bookingRepository.countOverlappingBookings(102L, checkIn, checkOut)).thenReturn(1L);

        java.util.Map<Long, Boolean> result = bookingService.checkBatchAvailability(
                java.util.List.of(101L, 102L), checkIn, checkOut);

        assertEquals(Boolean.TRUE, result.get(101L));
        assertEquals(Boolean.FALSE, result.get(102L));
    }
}
