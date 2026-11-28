package com.hospitality.notification.dto;

public class EmailDeliveryResponse {
    private Long bookingId;
    private String recipientEmail;
    private boolean sent;
    private String status; // SENT, FAILED, SKIPPED, ALREADY_SENT
    private String message;

    public EmailDeliveryResponse() {}

    public EmailDeliveryResponse(Long bookingId, String recipientEmail, boolean sent, String status, String message) {
        this.bookingId = bookingId;
        this.recipientEmail = recipientEmail;
        this.sent = sent;
        this.status = status;
        this.message = message;
    }

    public Long getBookingId() { return bookingId; }
    public void setBookingId(Long bookingId) { this.bookingId = bookingId; }

    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }

    public boolean isSent() { return sent; }
    public void setSent(boolean sent) { this.sent = sent; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
