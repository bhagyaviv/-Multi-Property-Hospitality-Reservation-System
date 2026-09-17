package com.hospitality.notification.dto;

import java.time.LocalDateTime;

public class NotificationResponse {
    private Long notificationId;
    private Long userId;
    private Long bookingId;
    private String message;
    private String type;
    private LocalDateTime createdAt;
    private String status;

    public NotificationResponse() {}

    public NotificationResponse(Long notificationId, Long userId, Long bookingId, String message, String type, LocalDateTime createdAt, String status) {
        this.notificationId = notificationId;
        this.userId = userId;
        this.bookingId = bookingId;
        this.message = message;
        this.type = type;
        this.createdAt = createdAt;
        this.status = status;
    }

    public Long getNotificationId() {
        return notificationId;
    }

    public void setNotificationId(Long notificationId) {
        this.notificationId = notificationId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
