package com.hospitality.notification.service;

import com.hospitality.notification.dto.BookingConfirmationEmailRequest;
import com.hospitality.notification.dto.EmailDeliveryResponse;
import com.hospitality.notification.dto.PasswordResetEmailRequest;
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

    @Value("${notification.email.enabled:true}")
    private boolean emailEnabled;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${notification.email.from:}")
    private String fromAddress;

    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider, EmailLogRepository emailLogRepository) {
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.emailLogRepository = emailLogRepository;
    }

    /**
     * Sends a booking confirmation email idempotently to the user's registered email address.
     * Duplicate confirmation emails for the same bookingId are prevented.
     * Failures are captured and returned without failing the caller's booking transaction.
     */
    public synchronized EmailDeliveryResponse sendBookingConfirmationEmail(BookingConfirmationEmailRequest request) {
        Long bookingId = request.getBookingId();
        String recipient = request.getRecipientEmail();
        String maskedRecipient = maskEmail(recipient);

        if (emailLogRepository.existsByBookingIdAndStatus(bookingId, "SENT")) {
            logger.info("Duplicate confirmation email prevented for booking #{} (recipient: {})", bookingId, maskedRecipient);
            return new EmailDeliveryResponse(
                    bookingId,
                    recipient,
                    false,
                    "ALREADY_SENT",
                    "Confirmation email was already sent for booking #" + bookingId + "."
            );
        }

        if (!emailEnabled || mailSender == null
                || mailUsername == null || mailUsername.isBlank()
                || mailPassword == null || mailPassword.isBlank()) {
            String reason = "Gmail SMTP credentials not configured (set MAIL_USERNAME and MAIL_PASSWORD environment variables).";
            logger.warn("Skipping confirmation email for booking #{} (recipient: {}): {}", bookingId, maskedRecipient, reason);
            saveOrUpdateLog(bookingId, recipient, "SKIPPED", reason);
            return new EmailDeliveryResponse(bookingId, recipient, false, "SKIPPED", reason);
        }

        try {
            String effectiveFrom = (fromAddress != null && !fromAddress.isBlank()) ? fromAddress : mailUsername;

            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(effectiveFrom);
            message.setTo(recipient);
            message.setSubject("GrandStay Booking Confirmation - Reservation #" + bookingId);
            message.setText(buildEmailBody(request));

            mailSender.send(message);

            logger.info("Booking confirmation email sent to {} for booking #{}", maskedRecipient, bookingId);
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
            logger.error("Failed to send booking confirmation email to {} for booking #{}: {}", maskedRecipient, bookingId, errMsg);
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
                "--- Reservation & Payment Details ---%n" +
                "Booking ID        : #%d%n" +
                "Customer Name     : %s%n" +
                "Registered Email  : %s%n" +
                "Property          : %s%n" +
                "Room              : %s%n" +
                "Check-In Date     : %s%n" +
                "Check-Out Date    : %s%n" +
                "Amount Paid       : $%.2f%n" +
                "Payment Status    : %s%n%n" +
                "We look forward to welcoming you!%n" +
                "GrandStay Hospitality Services",
                req.getCustomerName(),
                req.getBookingId(),
                req.getCustomerName(),
                req.getRecipientEmail(),
                req.getPropertyName(),
                roomLabel,
                req.getCheckInDate(),
                req.getCheckOutDate(),
                req.getPaymentAmount(),
                req.getPaymentStatus()
        );
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int atIdx = email.indexOf('@');
        if (atIdx <= 2) return "***" + email.substring(atIdx);
        return email.substring(0, 2) + "***" + email.substring(atIdx);
    }

    private String truncate(String value, int maxLen) {
        if (value == null) return null;
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    /**
     * Sends a password reset email via Gmail SMTP without logging the reset link or token.
     */
    public EmailDeliveryResponse sendPasswordResetEmail(PasswordResetEmailRequest request) {
        String recipient = request.getRecipientEmail();
        String maskedRecipient = maskEmail(recipient);

        if (!emailEnabled || mailSender == null
                || mailUsername == null || mailUsername.isBlank()
                || mailPassword == null || mailPassword.isBlank()) {
            String reason = "Gmail SMTP credentials not configured (set MAIL_USERNAME and MAIL_PASSWORD environment variables).";
            logger.warn("Skipping password reset email for {}: {}", maskedRecipient, reason);
            return new EmailDeliveryResponse(null, recipient, false, "SKIPPED", reason);
        }

        try {
            String effectiveFrom = (fromAddress != null && !fromAddress.isBlank()) ? fromAddress : mailUsername;

            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(effectiveFrom);
            message.setTo(recipient);
            message.setSubject("GrandStay Password Reset Request");
            message.setText(buildPasswordResetBody(request));

            mailSender.send(message);

            logger.info("Password reset email sent to {}", maskedRecipient);
            return new EmailDeliveryResponse(
                    null,
                    recipient,
                    true,
                    "SENT",
                    "Password reset instructions sent."
            );
        } catch (Exception ex) {
            String errMsg = ex.getMessage() != null ? ex.getMessage() : "Unknown SMTP error";
            logger.error("Failed to send password reset email to {}: {}", maskedRecipient, errMsg);
            return new EmailDeliveryResponse(
                    null,
                    recipient,
                    false,
                    "FAILED",
                    "Email delivery failed."
            );
        }
    }

    private String buildPasswordResetBody(PasswordResetEmailRequest req) {
        String name = (req.getCustomerName() != null && !req.getCustomerName().isBlank())
                ? req.getCustomerName()
                : "Valued Guest";
        int mins = req.getExpiryMinutes() > 0 ? req.getExpiryMinutes() : 15;
        return String.format(
                "Hello %s,%n%n" +
                "We received a request to reset the password for your GrandStay Hospitality account.%n%n" +
                "Click the secure link below to set a new password (valid for %d minutes):%n" +
                "%s%n%n" +
                "For your security, this link can only be used once and will expire in %d minutes.%n" +
                "If you did not request a password reset, you can safely ignore this email — your password will remain unchanged.%n%n" +
                "Warm regards,%n" +
                "GrandStay Hospitality Security Team%n",
                name,
                mins,
                req.getResetLink(),
                mins
        );
    }
}
