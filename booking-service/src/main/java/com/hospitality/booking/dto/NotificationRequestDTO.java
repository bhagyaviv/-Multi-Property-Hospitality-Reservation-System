package com.hospitality.booking.dto;

public class NotificationRequestDTO {
    private Long userId;
    private Long bookingId;
    private String message;
    private String type;

    public NotificationRequestDTO() {}

    public NotificationRequestDTO(Long userId, Long bookingId, String message, String type) {
        this.userId = userId;
        this.bookingId = bookingId;
        this.message = message;
        this.type = type;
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
}
