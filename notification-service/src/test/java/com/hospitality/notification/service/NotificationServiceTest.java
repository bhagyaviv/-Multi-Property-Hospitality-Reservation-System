package com.hospitality.notification.service;

import com.hospitality.notification.dto.NotificationRequest;
import com.hospitality.notification.dto.NotificationResponse;
import com.hospitality.notification.entity.Notification;
import com.hospitality.notification.exception.ResourceNotFoundException;
import com.hospitality.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    private Notification sampleNotification;
    private NotificationRequest sampleRequest;

    @BeforeEach
    void setUp() {
        sampleNotification = new Notification(1L, 10L, 100L, "Booking confirmed successfully", "BOOKING_CONFIRMED", LocalDateTime.now(), "UNREAD");
        sampleRequest = new NotificationRequest(10L, 100L, "Booking confirmed successfully", "BOOKING_CONFIRMED");
    }

    @Test
    @DisplayName("createNotification saves and returns notification with UNREAD status")
    void testCreateNotification_Success() {
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification n = invocation.getArgument(0);
            n.setNotificationId(1L);
            n.setCreatedAt(LocalDateTime.now());
            return n;
        });

        NotificationResponse response = notificationService.createNotification(sampleRequest);

        assertNotNull(response);
        assertEquals(1L, response.getNotificationId());
        assertEquals(10L, response.getUserId());
        assertEquals("UNREAD", response.getStatus());
        assertEquals("BOOKING_CONFIRMED", response.getType());
        verify(notificationRepository, times(1)).save(any(Notification.class));
    }

    @Test
    @DisplayName("getNotificationsByUserId returns notifications ordered by created date")
    void testGetNotificationsByUserId() {
        when(notificationRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(sampleNotification));

        List<NotificationResponse> list = notificationService.getNotificationsByUserId(10L);

        assertEquals(1, list.size());
        assertEquals(10L, list.get(0).getUserId());
        assertEquals("Booking confirmed successfully", list.get(0).getMessage());
    }

    @Test
    @DisplayName("markAsRead updates status to READ when notification exists")
    void testMarkAsRead_Success() {
        when(notificationRepository.findById(1L)).thenReturn(Optional.of(sampleNotification));
        when(notificationRepository.save(any(Notification.class))).thenReturn(sampleNotification);

        NotificationResponse response = notificationService.markAsRead(1L);

        assertNotNull(response);
        assertEquals("READ", sampleNotification.getStatus());
        verify(notificationRepository).save(sampleNotification);
    }

    @Test
    @DisplayName("getNotificationById returns response when notification exists")
    void testGetNotificationById_Success() {
        when(notificationRepository.findById(1L)).thenReturn(Optional.of(sampleNotification));

        NotificationResponse response = notificationService.getNotificationById(1L);

        assertNotNull(response);
        assertEquals(1L, response.getNotificationId());
        assertEquals(10L, response.getUserId());
        assertEquals("UNREAD", response.getStatus());
        verify(notificationRepository).findById(1L);
    }

    @Test
    @DisplayName("getNotificationById throws ResourceNotFoundException when notification ID not found")
    void testGetNotificationById_NotFound() {
        when(notificationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> notificationService.getNotificationById(999L));
        verify(notificationRepository).findById(999L);
    }

    @Test
    @DisplayName("markAsRead throws ResourceNotFoundException when notification ID not found")
    void testMarkAsRead_NotFound() {
        when(notificationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> notificationService.markAsRead(999L));
        verify(notificationRepository, never()).save(any());
    }
}
