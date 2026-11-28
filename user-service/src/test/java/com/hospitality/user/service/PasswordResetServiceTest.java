package com.hospitality.user.service;

import com.hospitality.user.dto.ForgotPasswordRequest;
import com.hospitality.user.dto.PasswordResetEmailDTO;
import com.hospitality.user.dto.ResetPasswordRequest;
import com.hospitality.user.entity.PasswordResetToken;
import com.hospitality.user.entity.User;
import com.hospitality.user.exception.RateLimitExceededException;
import com.hospitality.user.repository.PasswordResetTokenRepository;
import com.hospitality.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private RestTemplate restTemplate;

    private PasswordEncoder passwordEncoder;
    private PasswordResetRateLimiter rateLimiter;
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        rateLimiter = new PasswordResetRateLimiter(3, 15);
        service = new PasswordResetService(userRepository, tokenRepository, passwordEncoder, rateLimiter, restTemplate);
        ReflectionTestUtils.setField(service, "frontendBaseUrl", "http://localhost:3001");
    }

    @Test
    void validRegisteredEmailInvalidatesPreviousTokensHashesTokenAndSendsEmail() {
        User user = new User(10L, "Alice", "alice@example.com", passwordEncoder.encode("OldPass@123"), "USER", LocalDateTime.now());
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.save(any(PasswordResetToken.class))).thenAnswer(inv -> inv.getArgument(0));

        ForgotPasswordRequest req = new ForgotPasswordRequest();
        req.setEmail("alice@example.com");

        String msg = service.requestPasswordReset(req, "127.0.0.1");

        assertThat(msg).isEqualTo(PasswordResetService.GENERIC_FORGOT_PASSWORD_MESSAGE);
        verify(tokenRepository).invalidateActiveTokensByUserId(10L);

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        PasswordResetToken saved = tokenCaptor.getValue();
        assertThat(saved.getTokenHash()).hasSize(64);
        assertThat(saved.isUsed()).isFalse();
        assertThat(saved.getExpiryTime()).isAfter(LocalDateTime.now().plusMinutes(14));

        ArgumentCaptor<PasswordResetEmailDTO> emailCaptor = ArgumentCaptor.forClass(PasswordResetEmailDTO.class);
        verify(restTemplate).postForObject(
                eq("http://notification-service/api/notifications/email/password-reset"),
                emailCaptor.capture(),
                eq(Object.class));
        assertThat(emailCaptor.getValue().getRecipientEmail()).isEqualTo("alice@example.com");
        assertThat(emailCaptor.getValue().getResetLink()).startsWith("http://localhost:3001/reset-password?token=");
        assertThat(emailCaptor.getValue().getExpiryMinutes()).isEqualTo(15);
    }

    @Test
    void unknownEmailReturnsSameGenericResponseWithoutCreatingTokenOrSendingEmail() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        ForgotPasswordRequest req = new ForgotPasswordRequest();
        req.setEmail("nobody@example.com");

        String msg = service.requestPasswordReset(req, "127.0.0.1");

        assertThat(msg).isEqualTo(PasswordResetService.GENERIC_FORGOT_PASSWORD_MESSAGE);
        verify(tokenRepository, never()).save(any());
        verify(restTemplate, never()).postForObject(anyString(), any(), any());
    }

    @Test
    void emailFailureStillReturnsGenericMessageSafely() {
        User user = new User(10L, "Alice", "alice@example.com", passwordEncoder.encode("OldPass@123"), "USER", LocalDateTime.now());
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.save(any(PasswordResetToken.class))).thenAnswer(inv -> inv.getArgument(0));
        when(restTemplate.postForObject(anyString(), any(), any())).thenThrow(new RestClientException("SMTP down"));

        ForgotPasswordRequest req = new ForgotPasswordRequest();
        req.setEmail("alice@example.com");

        String msg = service.requestPasswordReset(req, "127.0.0.1");
        assertThat(msg).isEqualTo(PasswordResetService.GENERIC_FORGOT_PASSWORD_MESSAGE);
    }

    @Test
    void rateLimitsExcessiveForgotPasswordRequests() {
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        ForgotPasswordRequest req = new ForgotPasswordRequest();
        req.setEmail("spam@example.com");

        service.requestPasswordReset(req, "10.0.0.1");
        service.requestPasswordReset(req, "10.0.0.1");
        service.requestPasswordReset(req, "10.0.0.1");

        assertThatThrownBy(() -> service.requestPasswordReset(req, "10.0.0.1"))
                .isInstanceOf(RateLimitExceededException.class);
    }

    @Test
    void resetsPasswordWithValidTokenAndMarksUsed() {
        User user = new User(10L, "Alice", "alice@example.com", passwordEncoder.encode("OldPass@123"), "USER", LocalDateTime.now());
        String rawToken = "valid-raw-token-123";
        PasswordResetToken tokenEntity = new PasswordResetToken();
        tokenEntity.setId(1L);
        tokenEntity.setUser(user);
        tokenEntity.setTokenHash(PasswordResetService.sha256Hex(rawToken));
        tokenEntity.setExpiryTime(LocalDateTime.now().plusMinutes(10));
        tokenEntity.setUsed(false);

        when(tokenRepository.findByTokenHash(PasswordResetService.sha256Hex(rawToken))).thenReturn(Optional.of(tokenEntity));

        ResetPasswordRequest req = new ResetPasswordRequest();
        req.setToken(rawToken);
        req.setNewPassword("NewStrong@2026");
        req.setConfirmPassword("NewStrong@2026");

        service.resetPassword(req);

        assertThat(passwordEncoder.matches("NewStrong@2026", user.getPassword())).isTrue();
        assertThat(user.getPasswordUpdatedAt()).isNotNull();
        assertThat(tokenEntity.isUsed()).isTrue();
        verify(tokenRepository).invalidateActiveTokensByUserId(10L);
    }

    @Test
    void rejectsExpiredInvalidReusedMismatchAndWeakPasswords() {
        ResetPasswordRequest mismatch = new ResetPasswordRequest();
        mismatch.setToken("abc");
        mismatch.setNewPassword("Strong@123");
        mismatch.setConfirmPassword("Other@123");
        assertThatThrownBy(() -> service.resetPassword(mismatch))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("match");

        ResetPasswordRequest weak = new ResetPasswordRequest();
        weak.setToken("abc");
        weak.setNewPassword("weak");
        weak.setConfirmPassword("weak");
        assertThatThrownBy(() -> service.resetPassword(weak))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 8 characters");

        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());
        ResetPasswordRequest invalid = new ResetPasswordRequest();
        invalid.setToken("unknown-token");
        invalid.setNewPassword("Strong@123");
        invalid.setConfirmPassword("Strong@123");
        assertThatThrownBy(() -> service.resetPassword(invalid))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid");

        User user = new User(10L, "Alice", "alice@example.com", "hash", "USER", LocalDateTime.now());
        PasswordResetToken usedToken = new PasswordResetToken();
        usedToken.setUser(user);
        usedToken.setTokenHash(PasswordResetService.sha256Hex("used-tok"));
        usedToken.setExpiryTime(LocalDateTime.now().plusMinutes(10));
        usedToken.setUsed(true);
        when(tokenRepository.findByTokenHash(PasswordResetService.sha256Hex("used-tok"))).thenReturn(Optional.of(usedToken));

        ResetPasswordRequest reused = new ResetPasswordRequest();
        reused.setToken("used-tok");
        reused.setNewPassword("Strong@123");
        reused.setConfirmPassword("Strong@123");
        assertThatThrownBy(() -> service.resetPassword(reused))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already been used");

        PasswordResetToken expiredToken = new PasswordResetToken();
        expiredToken.setUser(user);
        expiredToken.setTokenHash(PasswordResetService.sha256Hex("exp-tok"));
        expiredToken.setExpiryTime(LocalDateTime.now().minusMinutes(1));
        expiredToken.setUsed(false);
        when(tokenRepository.findByTokenHash(PasswordResetService.sha256Hex("exp-tok"))).thenReturn(Optional.of(expiredToken));

        ResetPasswordRequest expired = new ResetPasswordRequest();
        expired.setToken("exp-tok");
        expired.setNewPassword("Strong@123");
        expired.setConfirmPassword("Strong@123");
        assertThatThrownBy(() -> service.resetPassword(expired))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expired");
    }
}
