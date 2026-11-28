package com.hospitality.notification.service;

import com.hospitality.notification.dto.BookingConfirmationEmailRequest;
import com.hospitality.notification.dto.EmailDeliveryResponse;
import com.hospitality.notification.entity.EmailLog;
import com.hospitality.notification.repository.EmailLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final EmailLogRepository emailLogRepository;

    @Value("${notification.email.enabled:false}")
    private boolean emailEnabled;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${notification.email.from:noreply@grandstay.local}")
    private String fromAddress;

    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider, EmailLogRepository emailLogRepository) {
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.emailLogRepository = emailLogRepository;
    }

    /**
     * Sends a booking confirmation email idempotently.
     * Duplicate confirmation emails for the same bookingId are prevented.
     * Failures are captured and returned without failing the caller's booking transaction.
     */
    public synchronized EmailDeliveryResponse sendBookingConfirmationEmail(BookingConfirmationEmailRequest request) {
        Long bookingId = request.getBookingId();
        String recipient = request.getRecipientEmail();

        if (emailLogRepository.existsByBookingIdAndStatus(bookingId, "SENT")) {
            logger.info("Duplicate confirmation email prevented for booking #{}", bookingId);
            return new EmailDeliveryResponse(
                    bookingId,
                    recipient,
                    false,
                    "ALREADY_SENT",
                    "Confirmation email was already sent for booking #" + bookingId + "."
            );
        }

        if (!emailEnabled || mailSender == null || mailUsername == null || mailUsername.isBlank()) {
            String reason = "SMTP email delivery is not configured (set NOTIFICATION_EMAIL_ENABLED=true, MAIL_USERNAME, and MAIL_PASSWORD).";
            logger.warn("Skipping confirmation email for booking #{}: {}", bookingId, reason);
            saveOrUpdateLog(bookingId, recipient, "SKIPPED", reason);
            return new EmailDeliveryResponse(bookingId, recipient, false, "SKIPPED", reason);
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(recipient);
            message.setSubject("GrandStay Booking Confirmation - Reservation #" + bookingId);
            message.setText(buildEmailBody(request));

            mailSender.send(message);

            logger.info("Booking confirmation email sent to {} for booking #{}", recipient, bookingId);
            saveOrUpdateLog(bookingId, recipient, "SENT", null);
            return new EmailDeliveryResponse(
                    bookingId,
                    recipient,
                    true,
                    "SENT",
                    "Booking confirmation email sent to " + recipient + " for booking #" + bookingId + "."
            );
        } catch (Exception ex) {
            String errMsg = ex.getMessage() != null ? ex.getMessage() : "Unknown SMTP error";
            logger.error("Failed to send booking confirmation email to {} for booking #{}: {}", recipient, bookingId, errMsg);
            saveOrUpdateLog(bookingId, recipient, "FAILED", truncate(errMsg, 490));
            return new EmailDeliveryResponse(
                    bookingId,
                    recipient,
                    false,
                    "FAILED",
                    "Email delivery failed: " + errMsg
            );
        }
    }

    private void saveOrUpdateLog(Long bookingId, String recipient, String status, String errorMessage) {
        EmailLog log = emailLogRepository.findByBookingId(bookingId)
                .orElseGet(() -> new EmailLog(bookingId, recipient, status, errorMessage));
        log.setRecipientEmail(recipient);
        log.setStatus(status);
        log.setErrorMessage(errorMessage);
        emailLogRepository.save(log);
    }

    private String buildEmailBody(BookingConfirmationEmailRequest req) {
        String roomLabel = req.getRoomType() != null && !req.getRoomType().isBlank()
                ? req.getRoomNumber() + " (" + req.getRoomType() + ")"
                : req.getRoomNumber();
        return String.format(
                "Dear %s,%n%n" +
                "Thank you for choosing GrandStay! Your reservation is now CONFIRMED.%n%n" +
                "--- Reservation Details ---%n" +
                "Booking ID     : #%d%n" +
                "Property       : %s%n" +
                "Room           : %s%n" +
                "Check-In Date  : %s%n" +
                "Check-Out Date : %s%n" +
                "Payment Amount : $%.2f%n" +
                "Payment Status : %s%n%n" +
                "We look forward to welcoming you!%n" +
                "GrandStay Hospitality Services",
                req.getCustomerName(),
                req.getBookingId(),
                req.getPropertyName(),
                roomLabel,
                req.getCheckInDate(),
                req.getCheckOutDate(),
                req.getPaymentAmount(),
                req.getPaymentStatus()
        );
    }

    private String truncate(String value, int maxLen) {
        if (value == null) return null;
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
