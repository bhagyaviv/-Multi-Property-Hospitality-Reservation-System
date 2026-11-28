package com.hospitality.booking.service;

import com.hospitality.booking.dto.BookingRequest;
import com.hospitality.booking.dto.BookingResponse;
import com.hospitality.booking.dto.NotificationRequestDTO;
import com.hospitality.booking.dto.RoomDTO;
import com.hospitality.booking.entity.Booking;
import com.hospitality.booking.exception.InvalidBookingDatesException;
import com.hospitality.booking.exception.ResourceNotFoundException;
import com.hospitality.booking.exception.RoomAlreadyBookedException;
import com.hospitality.booking.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class BookingService {

    private static final Logger logger = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookingRepository;
    private final RestTemplate restTemplate;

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

        // 3. Double booking prevention with per-room synchronization
        Object lock = roomLocks.computeIfAbsent(request.getRoomId(), k -> new Object());
        synchronized (lock) {
            long overlappingCount = bookingRepository.countOverlappingBookings(
                    request.getRoomId(), checkIn, checkOut
            );

            if (overlappingCount > 0) {
                logger.warn("Double booking attempt detected for Room ID: {} between {} and {}",
                        request.getRoomId(), checkIn, checkOut);
                throw new RoomAlreadyBookedException("Room is already booked for the selected dates.");
            }

            // 4. Save confirmed booking
            Booking booking = new Booking();
            booking.setUserId(request.getUserId());
            booking.setRoomId(request.getRoomId());
            booking.setCheckInDate(checkIn);
            booking.setCheckOutDate(checkOut);
            booking.setStatus("CONFIRMED");

            Booking saved = bookingRepository.save(booking);

            // 5. Update room availability status if checkIn is today
            if (!checkIn.isAfter(LocalDate.now())) {
                updateRoomAvailability(request.getRoomId(), "BOOKED");
            }

            // 6. Asynchronously or synchronously send notification
            sendNotification(
                    saved.getUserId(),
                    saved.getBookingId(),
                    "Your booking #" + saved.getBookingId() + " for room " + room.getRoomNumber() +
                            " (" + room.getRoomType() + ") from " + checkIn + " to " + checkOut + " is CONFIRMED.",
                    "BOOKING_CONFIRMED"
            );

            return mapToResponse(saved);
        }
    }

    @Transactional
    public BookingResponse cancelBooking(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));

        if ("CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new IllegalStateException("Booking is already cancelled");
        }

        booking.setStatus("CANCELLED");
        Booking updated = bookingRepository.save(booking);

        // Update room availability status back to AVAILABLE
        updateRoomAvailability(booking.getRoomId(), "AVAILABLE");

        // Send cancellation notification
        sendNotification(
                updated.getUserId(),
                updated.getBookingId(),
                "Your booking #" + updated.getBookingId() + " for room ID " + updated.getRoomId() +
                        " from " + updated.getCheckInDate() + " to " + updated.getCheckOutDate() + " has been CANCELLED.",
                "BOOKING_CANCELLED"
        );

        return mapToResponse(updated);
    }

    public BookingResponse getBookingById(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));
        return mapToResponse(booking);
    }

    public List<BookingResponse> getBookingsByUserId(Long userId) {
        return bookingRepository.findByUserIdOrderByBookingDateDesc(userId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<BookingResponse> getAllBookings() {
        return bookingRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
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
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error communicating with room service");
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
        return new BookingResponse(
                booking.getBookingId(),
                booking.getUserId(),
                booking.getRoomId(),
                booking.getCheckInDate(),
                booking.getCheckOutDate(),
                booking.getBookingDate(),
                booking.getStatus()
        );
    }
}
