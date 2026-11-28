package com.hospitality.notification.controller;

import com.hospitality.notification.dto.BookingConfirmationEmailRequest;
import com.hospitality.notification.dto.EmailDeliveryResponse;
import com.hospitality.notification.dto.NotificationRequest;
import com.hospitality.notification.dto.NotificationResponse;
import com.hospitality.notification.dto.PasswordResetEmailRequest;
import com.hospitality.notification.security.SecurityUtils;
import com.hospitality.notification.security.UserPrincipal;
import com.hospitality.notification.service.EmailService;
import com.hospitality.notification.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final EmailService emailService;

    public NotificationController(NotificationService notificationService, EmailService emailService) {
        this.notificationService = notificationService;
        this.emailService = emailService;
    }

    @PostMapping
    public ResponseEntity<NotificationResponse> createNotification(@Valid @RequestBody NotificationRequest request) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin()) {
            throw new AccessDeniedException("Regular users are not authorized to create notifications directly");
        }
        NotificationResponse created = notificationService.createNotification(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<NotificationResponse>> getNotificationsByUserId(@PathVariable("userId") Long userId) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin() && !userId.equals(currentUser.userId())) {
            throw new AccessDeniedException("You are not authorized to view another user's notifications");
        }
        List<NotificationResponse> notifications = notificationService.getNotificationsByUserId(userId);
        return ResponseEntity.ok(notifications);
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<NotificationResponse> markAsRead(@PathVariable("id") Long id) {
        NotificationResponse existing = notificationService.getNotificationById(id);
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin() && !existing.getUserId().equals(currentUser.userId())) {
            throw new AccessDeniedException("You are not authorized to mark this notification as read");
        }
        NotificationResponse updated = notificationService.markAsRead(id);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/email/booking-confirmation")
    public ResponseEntity<EmailDeliveryResponse> sendBookingConfirmationEmail(
            @Valid @RequestBody BookingConfirmationEmailRequest request) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin()) {
            throw new AccessDeniedException("Regular users are not authorized to trigger confirmation emails directly");
        }
        EmailDeliveryResponse result = emailService.sendBookingConfirmationEmail(request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/email/password-reset")
    public ResponseEntity<EmailDeliveryResponse> sendPasswordResetEmail(
            @Valid @RequestBody PasswordResetEmailRequest request) {
        UserPrincipal currentUser = SecurityUtils.getCurrentUser();
        if (currentUser != null && !SecurityUtils.isCurrentUserAdmin()) {
            throw new AccessDeniedException("Regular users are not authorized to trigger password reset emails directly");
        }
        EmailDeliveryResponse result = emailService.sendPasswordResetEmail(request);
        return ResponseEntity.ok(result);
    }
}
