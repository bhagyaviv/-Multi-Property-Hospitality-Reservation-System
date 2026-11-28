package com.hospitality.notification.service;

import com.hospitality.notification.dto.BookingConfirmationEmailRequest;
import com.hospitality.notification.dto.EmailDeliveryResponse;
import com.hospitality.notification.entity.EmailLog;
import com.hospitality.notification.repository.EmailLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Mock
    private EmailLogRepository emailLogRepository;

    private EmailService emailService;
    private BookingConfirmationEmailRequest sampleRequest;

    @BeforeEach
    void setUp() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);
        emailService = new EmailService(mailSenderProvider, emailLogRepository);
        ReflectionTestUtils.setField(emailService, "emailEnabled", true);
        ReflectionTestUtils.setField(emailService, "mailUsername", "noreply@grandstay.local");
        ReflectionTestUtils.setField(emailService, "mailPassword", "test-app-password");
        ReflectionTestUtils.setField(emailService, "fromAddress", "noreply@grandstay.local");

        sampleRequest = new BookingConfirmationEmailRequest(
                101L,
                10L,
                "Alice Guest",
                "alice@hospitality.com",
                "GrandStay Seaside Resort",
                "204",
                "Deluxe Ocean View",
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 4),
                450.0,
                "PAID"
        );
    }

    @Test
    @DisplayName("Should send confirmation email with all booking details when SMTP is enabled")
    void testSendBookingConfirmationEmail_Success() {
        when(emailLogRepository.existsByBookingIdAndStatus(101L, "SENT")).thenReturn(false);
        when(emailLogRepository.findByBookingId(101L)).thenReturn(Optional.empty());

        EmailDeliveryResponse resp = emailService.sendBookingConfirmationEmail(sampleRequest);

        assertTrue(resp.isSent());
        assertEquals("SENT", resp.getStatus());
        assertEquals("alice@hospitality.com", resp.getRecipientEmail());

        ArgumentCaptor<SimpleMailMessage> msgCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(msgCaptor.capture());

        String body = msgCaptor.getValue().getText();
        assertNotNull(body);
        assertTrue(body.contains("Alice Guest"));
        assertTrue(body.contains("alice@hospitality.com"));
        assertTrue(body.contains("#101"));
        assertTrue(body.contains("GrandStay Seaside Resort"));
        assertTrue(body.contains("204"));
        assertTrue(body.contains("2026-12-01"));
        assertTrue(body.contains("2026-12-04"));
        assertTrue(body.contains("450.00"));
        assertTrue(body.contains("PAID"));

        verify(emailLogRepository).save(any(EmailLog.class));
    }

    @Test
    @DisplayName("Should handle SMTP failure gracefully without throwing exception")
    void testSendBookingConfirmationEmail_SmtpFailure() {
        when(emailLogRepository.existsByBookingIdAndStatus(101L, "SENT")).thenReturn(false);
        when(emailLogRepository.findByBookingId(101L)).thenReturn(Optional.empty());
        doThrow(new MailSendException("SMTP connection refused")).when(mailSender).send(any(SimpleMailMessage.class));

        EmailDeliveryResponse resp = emailService.sendBookingConfirmationEmail(sampleRequest);

        assertFalse(resp.isSent());
        assertEquals("FAILED", resp.getStatus());
        assertTrue(resp.getMessage().contains("SMTP connection refused"));
        verify(emailLogRepository).save(any(EmailLog.class));
    }

    @Test
    @DisplayName("Should prevent duplicate confirmation emails for the same booking ID")
    void testSendBookingConfirmationEmail_DuplicatePrevented() {
        when(emailLogRepository.existsByBookingIdAndStatus(101L, "SENT")).thenReturn(true);

        EmailDeliveryResponse resp = emailService.sendBookingConfirmationEmail(sampleRequest);

        assertFalse(resp.isSent());
        assertEquals("ALREADY_SENT", resp.getStatus());
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("Should return SKIPPED when SMTP email delivery is disabled")
    void testSendBookingConfirmationEmail_DisabledSkipped() {
        ReflectionTestUtils.setField(emailService, "emailEnabled", false);
        when(emailLogRepository.existsByBookingIdAndStatus(101L, "SENT")).thenReturn(false);
        when(emailLogRepository.findByBookingId(101L)).thenReturn(Optional.empty());

        EmailDeliveryResponse resp = emailService.sendBookingConfirmationEmail(sampleRequest);

        assertFalse(resp.isSent());
        assertEquals("SKIPPED", resp.getStatus());
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }
}
