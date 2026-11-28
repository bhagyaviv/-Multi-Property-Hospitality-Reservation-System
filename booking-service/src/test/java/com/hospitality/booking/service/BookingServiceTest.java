package com.hospitality.booking.service;

import com.hospitality.booking.dto.BookingRequest;
import com.hospitality.booking.dto.BookingResponse;
import com.hospitality.booking.dto.RoomDTO;
import com.hospitality.booking.entity.Booking;
import com.hospitality.booking.exception.InvalidBookingDatesException;
import com.hospitality.booking.exception.ResourceNotFoundException;
import com.hospitality.booking.exception.RoomAlreadyBookedException;
import com.hospitality.booking.repository.BookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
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
    @DisplayName("Should successfully create a confirmed booking for valid future dates")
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

        Booking savedBooking = new Booking();
        savedBooking.setBookingId(50L);
        savedBooking.setUserId(1L);
        savedBooking.setRoomId(101L);
        savedBooking.setCheckInDate(checkIn);
        savedBooking.setCheckOutDate(checkOut);
        savedBooking.setStatus("CONFIRMED");
        savedBooking.setBookingDate(LocalDateTime.now());

        when(bookingRepository.save(any(Booking.class))).thenReturn(savedBooking);

        BookingResponse response = bookingService.createBooking(request);

        assertNotNull(response);
        assertEquals(50L, response.getBookingId());
        assertEquals("CONFIRMED", response.getStatus());
        assertEquals(101L, response.getRoomId());
        assertEquals(1L, response.getUserId());
        verify(bookingRepository, times(1)).save(any(Booking.class));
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
}
