package com.hospitality.booking.controller;

import com.hospitality.booking.dto.AvailabilityBatchRequest;
import com.hospitality.booking.dto.BookingRequest;
import com.hospitality.booking.dto.BookingResponse;
import com.hospitality.booking.dto.PaymentRequest;
import com.hospitality.booking.security.SecurityUtils;
import com.hospitality.booking.security.UserPrincipal;
import com.hospitality.booking.service.BookingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<BookingResponse> createBooking(@Valid @RequestBody BookingRequest request) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin()) {
            if (request.getUserId() != null && !request.getUserId().equals(currentUser.userId())) {
                throw new AccessDeniedException("You cannot create a booking on behalf of another user");
            }
            request.setUserId(currentUser.userId());
        }
        BookingResponse created = bookingService.createBooking(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<BookingResponse> getBookingById(@PathVariable("id") Long id) {
        BookingResponse booking = bookingService.getBookingById(id);
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin() && !booking.getUserId().equals(currentUser.userId())) {
            throw new AccessDeniedException("You are not authorized to view this booking");
        }
        return ResponseEntity.ok(booking);
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<BookingResponse>> getBookingsByUserId(@PathVariable("userId") Long userId) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin() && !userId.equals(currentUser.userId())) {
            throw new AccessDeniedException("You are not authorized to view another user's bookings");
        }
        List<BookingResponse> bookings = bookingService.getBookingsByUserId(userId);
        return ResponseEntity.ok(bookings);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<BookingResponse>> getAllBookings() {
        List<BookingResponse> bookings = bookingService.getAllBookings();
        return ResponseEntity.ok(bookings);
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<BookingResponse> cancelBooking(@PathVariable("id") Long id) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        BookingResponse existing = bookingService.getBookingById(id);
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin() && !existing.getUserId().equals(currentUser.userId())) {
            throw new AccessDeniedException("You are not authorized to cancel this booking");
        }
        BookingResponse cancelled = bookingService.cancelBooking(id);
        return ResponseEntity.ok(cancelled);
    }

    @PostMapping("/{id}/pay")
    public ResponseEntity<BookingResponse> processPayment(
            @PathVariable("id") Long id,
            @RequestBody(required = false) PaymentRequest paymentRequest,
            HttpServletRequest httpRequest) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        BookingResponse existing = bookingService.getBookingById(id);
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin() && !existing.getUserId().equals(currentUser.userId())) {
            throw new AccessDeniedException("You are not authorized to pay for this booking");
        }
        String authHeader = httpRequest.getHeader("Authorization");
        BookingResponse confirmed = bookingService.processPayment(id, paymentRequest, authHeader);
        return ResponseEntity.ok(confirmed);
    }

    @GetMapping("/availability")
    public ResponseEntity<java.util.Map<String, Object>> checkRoomAvailability(
            @RequestParam("roomId") Long roomId,
            @RequestParam("checkInDate") java.time.LocalDate checkInDate,
            @RequestParam("checkOutDate") java.time.LocalDate checkOutDate) {
        boolean available = bookingService.isRoomAvailableForDates(roomId, checkInDate, checkOutDate);
        return ResponseEntity.ok(java.util.Map.of(
                "roomId", roomId,
                "checkInDate", checkInDate,
                "checkOutDate", checkOutDate,
                "available", available
        ));
    }

    @PostMapping("/availability/batch")
    public ResponseEntity<java.util.Map<Long, Boolean>> checkBatchAvailability(
            @RequestBody AvailabilityBatchRequest request) {
        java.util.Map<Long, Boolean> availability = bookingService.checkBatchAvailability(
                request.getRoomIds(), request.getCheckInDate(), request.getCheckOutDate()
        );
        return ResponseEntity.ok(availability);
    }
}
