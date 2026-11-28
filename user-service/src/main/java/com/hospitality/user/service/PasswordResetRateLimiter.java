package com.hospitality.user.service;

import com.hospitality.user.exception.RateLimitExceededException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PasswordResetRateLimiter {

    private final int maxRequests;
    private final long windowMillis;
    private final Map<String, Deque<Long>> attempts = new ConcurrentHashMap<>();

    public PasswordResetRateLimiter(
            @Value("${password-reset.rate-limit.max-requests:5}") int maxRequests,
            @Value("${password-reset.rate-limit.window-minutes:15}") int windowMinutes) {
        this.maxRequests = Math.max(1, maxRequests);
        this.windowMillis = Math.max(1, windowMinutes) * 60_000L;
    }

    public void checkAndRecord(String key) {
        String normalized = (key == null || key.isBlank()) ? "unknown" : key.trim().toLowerCase();
        long now = Instant.now().toEpochMilli();
        long cutoff = now - windowMillis;

        Deque<Long> deque = attempts.computeIfAbsent(normalized, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
                deque.pollFirst();
            }
            if (deque.size() >= maxRequests) {
                throw new RateLimitExceededException("Too many password reset requests. Please try again later.");
            }
            deque.addLast(now);
        }
    }
}
