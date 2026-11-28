package com.hospitality.booking.service;

import com.hospitality.booking.dto.*;
import com.hospitality.booking.entity.Booking;
import com.hospitality.booking.exception.*;
import com.hospitality.booking.repository.BookingRepository;
import com.hospitality.booking.security.SecurityUtils;
import com.hospitality.booking.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class BookingService {

    private static final Logger logger = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookingRepository;
    private final RestTemplate restTemplate;

    @Value("${booking.payment.deadline-seconds:120}")
    private long paymentDeadlineSeconds = 120;

    // Concurrency lock map for fine-grained per-room locking
    private final ConcurrentHashMap<Long, Object> roomLocks = new ConcurrentHashMap<>();

    public BookingService(BookingRepository bookingRepository, RestTemplate restTemplate) {
        this.bookingRepository = bookingRepository;
        this.restTemplate = restTemplate;
    }

    @Transactional
    public BookingResponse createBooking(BookingRequest request) {
        LocalDate checkIn = request.getCheckInDate();
        LocalDate checkOut = request.getCheckOutDate();

        // 1. Date validation
        if (checkIn == null || checkOut == null) {
            throw new InvalidBookingDatesException("Check-in and check-out dates are required");
        }

        if (!checkOut.isAfter(checkIn)) {
            throw new InvalidBookingDatesException("Check-out date must be strictly after check-in date");
        }

        if (checkIn.isBefore(LocalDate.now())) {
            throw new InvalidBookingDatesException("Check-in date cannot be in the past");
        }

        // 2. Validate that room exists via Room Service
        RoomDTO room = fetchRoomDetails(request.getRoomId());
        if (room == null) {
            throw new ResourceNotFoundException("Room not found with id: " + request.getRoomId());
        }

        // 3. Double booking prevention & temporary hold with per-room synchronization
        Object lock = roomLocks.computeIfAbsent(request.getRoomId(), k -> new Object());
        synchronized (lock) {
            // Ensure any overdue pending bookings for this room are expired before checking
            // overlap
            expireOverdueBookingsForRoom(request.getRoomId());

            long overlappingCount = bookingRepository.countOverlappingBookings(
                    request.getRoomId(), checkIn, checkOut);

            if (overlappingCount > 0) {
                logger.warn("Double booking attempt detected for Room ID: {} between {} and {}",
                        request.getRoomId(), checkIn, checkOut);
                throw new RoomAlreadyBookedException("Room is already booked for the selected dates.");
            }

            long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
            double pricePerNight = room.getPrice() != null ? room.getPrice() : 0.0;
            double totalAmount = nights * pricePerNight;

            // 4. Save booking as PENDING_PAYMENT with configurable deadline
            Booking booking = new Booking();
            booking.setUserId(request.getUserId());
            booking.setRoomId(request.getRoomId());
            booking.setCheckInDate(checkIn);
            booking.setCheckOutDate(checkOut);
            booking.setStatus("PENDING_PAYMENT");
            booking.setPaymentStatus("PENDING");
            booking.setPaymentDeadline(LocalDateTime.now().plusSeconds(paymentDeadlineSeconds));
            booking.setTotalAmount(totalAmount);
            booking.setEmailSent(false);
            booking.setEmailStatus("PENDING");

            Booking saved = bookingRepository.save(booking);

            // 5. Temporarily reserve room availability if checkIn is today
            if (!checkIn.isAfter(LocalDate.now())) {
                updateRoomAvailability(request.getRoomId(), "BOOKED");
            }

            // 6. Send pending payment in-app notification
            sendNotification(
                    saved.getUserId(),
                    saved.getBookingId(),
                    "Your booking #" + saved.getBookingId() + " for room " + room.getRoomNumber() +
                            " (" + room.getRoomType() + ") is PENDING_PAYMENT. Complete payment before " +
                            saved.getPaymentDeadline() + " to confirm.",
                    "BOOKING_PENDING_PAYMENT");

            return mapToResponse(saved);
        }
    }

    @Transactional(noRollbackFor = { PaymentFailedException.class, PaymentExpiredException.class })
    public BookingResponse processPayment(Long bookingId, PaymentRequest paymentRequest, String authHeader) {
        Booking initial = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));

        Object lock = roomLocks.computeIfAbsent(initial.getRoomId(), k -> new Object());
        synchronized (lock) {
            Booking booking = bookingRepository.findById(bookingId)
                    .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));

            if ("CANCELLED".equalsIgnoreCase(booking.getStatus())) {
                throw new IllegalStateException("Cannot process payment for a cancelled booking");
            }

            if ("CONFIRMED".equalsIgnoreCase(booking.getStatus())
                    && "PAID".equalsIgnoreCase(booking.getPaymentStatus())) {
                return mapToResponse(booking);
            }

            // Enforce backend payment deadline expiry
            boolean isExpired = "EXPIRED".equalsIgnoreCase(booking.getStatus()) ||
                    ("PENDING_PAYMENT".equalsIgnoreCase(booking.getStatus())
                            && booking.getPaymentDeadline() != null
                            && LocalDateTime.now().isAfter(booking.getPaymentDeadline()));

            if (isExpired) {
                expireBookingInternal(booking);
                throw new PaymentExpiredException(
                        "Payment deadline has passed. Booking #" + bookingId
                                + " has expired and room availability has been released.");
            }

            // Simulated payment failure check
            if (paymentRequest != null && Boolean.TRUE.equals(paymentRequest.getSimulateFailure())) {
                booking.setPaymentStatus("FAILED");
                bookingRepository.save(booking);
                throw new PaymentFailedException(
                        "Simulated payment failed for booking #" + bookingId
                                + ". Please retry before the payment deadline.");
            }

            // Successful payment -> Confirm booking
            booking.setStatus("CONFIRMED");
            booking.setPaymentStatus("PAID");
            booking.setPaymentDate(LocalDateTime.now());

            if (!booking.getCheckInDate().isAfter(LocalDate.now())) {
                updateRoomAvailability(booking.getRoomId(), "BOOKED");
            }

            RoomDTO room = fetchRoomDetailsSafe(booking.getRoomId());
            String roomLabel = room != null ? room.getRoomNumber() + " (" + room.getRoomType() + ")"
                    : "ID " + booking.getRoomId();

            sendNotification(
                    booking.getUserId(),
                    booking.getBookingId(),
                    "Your booking #" + booking.getBookingId() + " for room " + roomLabel +
                            " from " + booking.getCheckInDate() + " to " + booking.getCheckOutDate() + " is CONFIRMED.",
                    "BOOKING_CONFIRMED");

            // Prevent duplicate confirmation emails
            if (!Boolean.TRUE.equals(booking.getEmailSent())) {
                dispatchConfirmationEmail(booking, room, authHeader);
            }

            Booking saved = bookingRepository.save(booking);
            return mapToResponse(saved);
        }
    }

    @Scheduled(fixedDelay = 10000)
    @Transactional
    public void expireOverdueBookings() {
        List<Booking> overdue = bookingRepository.findByStatusAndPaymentDeadlineBefore(
                "PENDING_PAYMENT", LocalDateTime.now());
        for (Booking b : overdue) {
            Object lock = roomLocks.computeIfAbsent(b.getRoomId(), k -> new Object());
            synchronized (lock) {
                Booking fresh = bookingRepository.findById(b.getBookingId()).orElse(null);
                if (fresh != null && "PENDING_PAYMENT".equalsIgnoreCase(fresh.getStatus())
                        && fresh.getPaymentDeadline() != null
                        && LocalDateTime.now().isAfter(fresh.getPaymentDeadline())) {
                    expireBookingInternal(fresh);
                }
            }
        }
    }

    private void expireOverdueBookingsForRoom(Long roomId) {
        List<Booking> overdue = bookingRepository.findByRoomIdAndStatusAndPaymentDeadlineBefore(
                roomId, "PENDING_PAYMENT", LocalDateTime.now());
        for (Booking b : overdue) {
            expireBookingInternal(b);
        }
    }

    private void expireBookingInternal(Booking booking) {
        if ("EXPIRED".equalsIgnoreCase(booking.getStatus())) {
            return;
        }
        booking.setStatus("EXPIRED");
        booking.setPaymentStatus("EXPIRED");
        bookingRepository.save(booking);

        releaseRoomIfUnused(booking.getRoomId());

        sendNotification(
                booking.getUserId(),
                booking.getBookingId(),
                "Your booking #" + booking.getBookingId() + " for room ID " + booking.getRoomId() +
                        " has EXPIRED because payment was not completed before the deadline.",
                "BOOKING_EXPIRED");
        logger.info("Expired unpaid booking #{} for room ID {}", booking.getBookingId(), booking.getRoomId());
    }

    @Transactional
    public BookingResponse cancelBooking(Long bookingId) {
        Booking initial = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));

        if ("CANCELLED".equalsIgnoreCase(initial.getStatus())) {
            throw new IllegalStateException("Booking is already cancelled");
        }
        if ("EXPIRED".equalsIgnoreCase(initial.getStatus())) {
            throw new IllegalStateException("Booking has already expired");
        }

        Long lockKey = initial.getRoomId() != null ? initial.getRoomId() : -1L;
        Object lock = roomLocks.computeIfAbsent(lockKey, k -> new Object());
        synchronized (lock) {
            Booking booking = bookingRepository.findById(bookingId)
                    .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));

            if ("CANCELLED".equalsIgnoreCase(booking.getStatus())) {
                throw new IllegalStateException("Booking is already cancelled");
            }
            if ("EXPIRED".equalsIgnoreCase(booking.getStatus())) {
                throw new IllegalStateException("Booking has already expired");
            }

            booking.setStatus("CANCELLED");
            Booking updated = bookingRepository.save(booking);

            releaseRoomIfUnused(booking.getRoomId());

            sendNotification(
                    updated.getUserId(),
                    updated.getBookingId(),
                    "Your booking #" + updated.getBookingId() + " for room ID " + updated.getRoomId() +
                            " from " + updated.getCheckInDate() + " to " + updated.getCheckOutDate()
                            + " has been CANCELLED.",
                    "BOOKING_CANCELLED");

            return mapToResponse(updated);
        }
    }

    @Transactional
    public BookingResponse getBookingById(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));
        if ("PENDING_PAYMENT".equalsIgnoreCase(booking.getStatus())
                && booking.getPaymentDeadline() != null
                && LocalDateTime.now().isAfter(booking.getPaymentDeadline())) {
            Object lock = roomLocks.computeIfAbsent(booking.getRoomId(), k -> new Object());
            synchronized (lock) {
                Booking fresh = bookingRepository.findById(id).orElse(booking);
                if ("PENDING_PAYMENT".equalsIgnoreCase(fresh.getStatus())
                        && fresh.getPaymentDeadline() != null
                        && LocalDateTime.now().isAfter(fresh.getPaymentDeadline())) {
                    expireBookingInternal(fresh);
                }
                booking = fresh;
            }
        }
        return mapToResponse(booking);
    }

    @Transactional
    public List<BookingResponse> getBookingsByUserId(Long userId) {
        expireOverdueBookings();
        return bookingRepository.findByUserIdOrderByBookingDateDesc(userId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public List<BookingResponse> getAllBookings() {
        expireOverdueBookings();
        return bookingRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Checks date-specific availability for a single room, expiring overdue holds first.
     * Returns true if no CONFIRMED or active PENDING_PAYMENT booking overlaps the requested dates.
     */
    @Transactional
    public boolean isRoomAvailableForDates(Long roomId, LocalDate checkInDate, LocalDate checkOutDate) {
        if (roomId == null || checkInDate == null || checkOutDate == null || !checkOutDate.isAfter(checkInDate)) {
            throw new InvalidBookingDatesException("Valid roomId, checkInDate, and checkOutDate (after checkInDate) are required");
        }
        expireOverdueBookingsForRoom(roomId);
        return bookingRepository.countOverlappingBookings(roomId, checkInDate, checkOutDate) == 0;
    }

    /**
     * Batch date-specific availability check for multiple rooms without exposing user booking details.
     */
    @Transactional
    public java.util.Map<Long, Boolean> checkBatchAvailability(List<Long> roomIds, LocalDate checkInDate, LocalDate checkOutDate) {
        if (checkInDate == null || checkOutDate == null || !checkOutDate.isAfter(checkInDate)) {
            throw new InvalidBookingDatesException("Valid checkInDate and checkOutDate (after checkInDate) are required");
        }
        expireOverdueBookings();
        java.util.Map<Long, Boolean> result = new java.util.HashMap<>();
        if (roomIds == null) {
            return result;
        }
        for (Long roomId : roomIds) {
            if (roomId != null) {
                boolean available = bookingRepository.countOverlappingBookings(roomId, checkInDate, checkOutDate) == 0;
                result.put(roomId, available);
            }
        }
        return result;
    }

    private void releaseRoomIfUnused(Long roomId) {
        LocalDate today = LocalDate.now();
        long activeToday = bookingRepository.countOverlappingBookings(roomId, today, today.plusDays(1));
        if (activeToday == 0) {
            updateRoomAvailability(roomId, "AVAILABLE");
        }
    }

    private void dispatchConfirmationEmail(Booking booking, RoomDTO room, String authHeader) {
        UserDTO user = fetchUserDetailsSafe(booking.getUserId(), authHeader);
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();

        // Resolve recipient strictly from trusted User Service data or matching
        // authenticated JWT identity (never hardcoded)
        String recipientEmail = null;
        if (user != null && user.getEmail() != null && !user.getEmail().isBlank()) {
            recipientEmail = user.getEmail();
        } else if (currentUser != null && booking.getUserId().equals(currentUser.userId())
                && currentUser.email() != null && !currentUser.email().isBlank()) {
            recipientEmail = currentUser.email();
        }

        if (recipientEmail == null || recipientEmail.isBlank()) {
            String reason = "Registered email address could not be resolved from User Service or authenticated session.";
            logger.warn("Skipping confirmation email for booking #{}: {}", booking.getBookingId(), reason);
            booking.setEmailSent(false);
            booking.setEmailStatus("FAILED");
            booking.setEmailError(reason);
            return;
        }

        String customerName = (user != null && user.getName() != null && !user.getName().isBlank())
                ? user.getName()
                : recipientEmail;

        String propertyName = "GrandStay Property";
        if (room != null && room.getPropertyId() != null) {
            PropertyDTO prop = fetchPropertyDetailsSafe(room.getPropertyId());
            if (prop != null && prop.getName() != null) {
                propertyName = prop.getName();
            } else {
                propertyName = "GrandStay Property #" + room.getPropertyId();
            }
        }

        String roomNumber = room != null && room.getRoomNumber() != null ? room.getRoomNumber()
                : String.valueOf(booking.getRoomId());
        String roomType = room != null && room.getRoomType() != null ? room.getRoomType() : "Standard";
        double amount = booking.getTotalAmount() != null ? booking.getTotalAmount() : 0.0;

        BookingConfirmationEmailDTO emailDTO = new BookingConfirmationEmailDTO(
                booking.getBookingId(),
                booking.getUserId(),
                customerName,
                recipientEmail,
                propertyName,
                roomNumber,
                roomType,
                booking.getCheckInDate(),
                booking.getCheckOutDate(),
                amount,
                booking.getPaymentStatus());

        booking.setEmailRecipient(recipientEmail);

        try {
            EmailDeliveryResponseDTO response = restTemplate.postForObject(
                    "http://notification-service/api/notifications/email/booking-confirmation",
                    emailDTO,
                    EmailDeliveryResponseDTO.class);
            if (response != null) {
                booking.setEmailSent(response.isSent());
                booking.setEmailStatus(response.getStatus());
                booking.setEmailError(response.isSent() ? null : response.getMessage());
            } else {
                booking.setEmailSent(false);
                booking.setEmailStatus("FAILED");
                booking.setEmailError("Empty response from notification-service email endpoint");
            }
        } catch (Exception e) {
            logger.warn("Email confirmation failed for booking #{} (booking remains CONFIRMED): {}",
                    booking.getBookingId(), e.getMessage());
            booking.setEmailSent(false);
            booking.setEmailStatus("FAILED");
            booking.setEmailError("Email service error: " + e.getMessage());
        }
    }

    private RoomDTO fetchRoomDetails(Long roomId) {
        try {
            return restTemplate.getForObject("http://room-service/api/rooms/" + roomId, RoomDTO.class);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                logger.warn("Room not found in room-service for roomId: {}", roomId);
                throw new ResourceNotFoundException("Room not found with id: " + roomId);
            }
            logger.error("Room service returned client error {}: {}", e.getStatusCode(), e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Downstream room service returned an error");
        } catch (ResourceAccessException e) {
            logger.error("Room service is unreachable or timed out for roomId: {}", roomId, e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Room service is currently unreachable");
        } catch (HttpStatusCodeException e) {
            logger.error("Room service returned server error {}: {}", e.getStatusCode(), e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Downstream room service returned an error");
        } catch (Exception e) {
            logger.error("Failed to fetch room details from room-service for roomId: {}", roomId, e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unexpected error communicating with room service");
        }
    }

    private RoomDTO fetchRoomDetailsSafe(Long roomId) {
        try {
            return restTemplate.getForObject("http://room-service/api/rooms/" + roomId, RoomDTO.class);
        } catch (Exception e) {
            logger.warn("Could not fetch room details for roomId {}: {}", roomId, e.getMessage());
            return null;
        }
    }

    private PropertyDTO fetchPropertyDetailsSafe(Long propertyId) {
        try {
            return restTemplate.getForObject("http://property-service/api/properties/" + propertyId, PropertyDTO.class);
        } catch (Exception e) {
            logger.warn("Could not fetch property details for propertyId {}: {}", propertyId, e.getMessage());
            return null;
        }
    }

    private UserDTO fetchUserDetailsSafe(Long userId, String authHeader) {
        try {
            HttpHeaders headers = new HttpHeaders();
            if (authHeader != null && !authHeader.isBlank()) {
                headers.set("Authorization", authHeader);
            }
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            ResponseEntity<UserDTO> resp = restTemplate.exchange(
                    "http://user-service/api/users/" + userId,
                    HttpMethod.GET,
                    entity,
                    UserDTO.class);
            return resp.getBody();
        } catch (Exception e) {
            logger.warn("Could not fetch user details for userId {}: {}", userId, e.getMessage());
            return null;
        }
    }

    private void updateRoomAvailability(Long roomId, String status) {
        try {
            restTemplate.put("http://room-service/api/rooms/" + roomId + "/availability?status=" + status, null);
        } catch (Exception e) {
            logger.warn("Could not update room availability status in room-service for roomId: {}", roomId, e);
        }
    }

    private void sendNotification(Long userId, Long bookingId, String message, String type) {
        try {
            NotificationRequestDTO dto = new NotificationRequestDTO(userId, bookingId, message, type);
            restTemplate.postForObject("http://notification-service/api/notifications", dto, Object.class);
        } catch (Exception e) {
            logger.warn("Could not send notification to notification-service: {}", e.getMessage());
        }
    }

    private BookingResponse mapToResponse(Booking booking) {
        BookingResponse resp = new BookingResponse(
                booking.getBookingId(),
                booking.getUserId(),
                booking.getRoomId(),
                booking.getCheckInDate(),
                booking.getCheckOutDate(),
                booking.getBookingDate(),
                booking.getStatus());
        resp.setPaymentDeadline(booking.getPaymentDeadline());
        resp.setPaymentStatus(booking.getPaymentStatus());
        resp.setTotalAmount(booking.getTotalAmount());
        resp.setPaymentDate(booking.getPaymentDate());
        resp.setEmailSent(booking.getEmailSent());
        resp.setEmailStatus(booking.getEmailStatus());
        resp.setEmailRecipient(booking.getEmailRecipient());
        resp.setEmailError(booking.getEmailError());
        resp.setServerTime(LocalDateTime.now());
        return resp;
    }
}
