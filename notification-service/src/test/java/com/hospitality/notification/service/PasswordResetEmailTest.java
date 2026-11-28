package com.hospitality.notification.service;

import com.hospitality.notification.dto.EmailDeliveryResponse;
import com.hospitality.notification.dto.PasswordResetEmailRequest;
import com.hospitality.notification.repository.EmailLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetEmailTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Mock
    private EmailLogRepository emailLogRepository;

    @Test
    void sendsPasswordResetEmailWhenConfiguredAndHandlesFailuresSafely() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);
        EmailService emailService = new EmailService(mailSenderProvider, emailLogRepository);
        ReflectionTestUtils.setField(emailService, "emailEnabled", true);
        ReflectionTestUtils.setField(emailService, "mailUsername", "noreply@grandstay.com");
        ReflectionTestUtils.setField(emailService, "mailPassword", "app-password");

        PasswordResetEmailRequest req = new PasswordResetEmailRequest();
        req.setRecipientEmail("alice@example.com");
        req.setCustomerName("Alice");
        req.setResetLink("http://localhost:3001/reset-password?token=abc123");
        req.setExpiryMinutes(15);

        EmailDeliveryResponse sent = emailService.sendPasswordResetEmail(req);
        assertThat(sent.isSent()).isTrue();
        assertThat(sent.getStatus()).isEqualTo("SENT");
        verify(mailSender).send(any(SimpleMailMessage.class));

        doThrow(new MailSendException("SMTP unavailable")).when(mailSender).send(any(SimpleMailMessage.class));
        EmailDeliveryResponse failed = emailService.sendPasswordResetEmail(req);
        assertThat(failed.isSent()).isFalse();
        assertThat(failed.getStatus()).isEqualTo("FAILED");
    }
}
