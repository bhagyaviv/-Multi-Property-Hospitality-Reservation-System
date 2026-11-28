package com.hospitality.user.service;

import com.hospitality.user.dto.ForgotPasswordRequest;
import com.hospitality.user.dto.PasswordResetEmailDTO;
import com.hospitality.user.dto.ResetPasswordRequest;
import com.hospitality.user.entity.PasswordResetToken;
import com.hospitality.user.entity.User;
import com.hospitality.user.repository.PasswordResetTokenRepository;
import com.hospitality.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class PasswordResetService {

    private static final Logger logger = LoggerFactory.getLogger(PasswordResetService.class);
    private static final int EXPIRY_MINUTES = 15;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern STRONG_PASSWORD_PATTERN = Pattern.compile(
            "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$");

    public static final String GENERIC_FORGOT_PASSWORD_MESSAGE =
            "If an account exists for this email address, password reset instructions have been sent.";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetRateLimiter rateLimiter;
    private final RestTemplate restTemplate;

    @Value("${frontend.base-url:http://localhost:5173}")
    private String frontendBaseUrl;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            PasswordResetRateLimiter rateLimiter,
            @Qualifier("loadBalancedRestTemplate") RestTemplate restTemplate) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        this.restTemplate = restTemplate;
    }

    @Transactional
    public String requestPasswordReset(ForgotPasswordRequest request, String clientKey) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        rateLimiter.checkAndRecord(normalizedEmail);
        if (clientKey != null && !clientKey.isBlank()) {
            rateLimiter.checkAndRecord("ip:" + clientKey);
        }

        Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
        if (userOpt.isEmpty()) {
            return GENERIC_FORGOT_PASSWORD_MESSAGE;
        }

        User user = userOpt.get();
        tokenRepository.invalidateActiveTokensByUserId(user.getUserId());

        String rawToken = generateSecureToken();
        String tokenHash = sha256Hex(rawToken);

        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(tokenHash);
        resetToken.setExpiryTime(LocalDateTime.now().plusMinutes(EXPIRY_MINUTES));
        resetToken.setUsed(false);
        tokenRepository.save(resetToken);

        String baseUrl = frontendBaseUrl != null ? frontendBaseUrl.replaceAll("/+$", "") : "http://localhost:5173";
        String resetLink = baseUrl + "/reset-password?token=" + rawToken;

        try {
            PasswordResetEmailDTO emailDto = new PasswordResetEmailDTO(
                    user.getEmail(),
                    user.getName(),
                    resetLink,
                    EXPIRY_MINUTES
            );
            restTemplate.postForObject(
                    "http://notification-service/api/notifications/email/password-reset",
                    emailDto,
                    Object.class
            );
        } catch (Exception ex) {
            logger.warn("Password reset email dispatch failed for userId={}: {}", user.getUserId(), ex.getMessage());
        }

        return GENERIC_FORGOT_PASSWORD_MESSAGE;
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("New password and confirm password do not match");
        }
        validatePasswordStrength(request.getNewPassword());

        String tokenHash = sha256Hex(request.getToken().trim());
        PasswordResetToken resetToken = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired password reset token"));

        if (resetToken.isUsed()) {
            throw new IllegalArgumentException("Password reset token has already been used");
        }
        if (resetToken.getExpiryTime().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Password reset token has expired");
        }

        User user = resetToken.getUser();
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setPasswordUpdatedAt(LocalDateTime.now());
        userRepository.save(user);

        resetToken.setUsed(true);
        tokenRepository.save(resetToken);
        tokenRepository.invalidateActiveTokensByUserId(user.getUserId());
    }

    private void validatePasswordStrength(String password) {
        if (password == null || !STRONG_PASSWORD_PATTERN.matcher(password).matches()) {
            throw new IllegalArgumentException(
                    "Password must be at least 8 characters and include uppercase, lowercase, number, and special character");
        }
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
