package com.hospitality.ai.service;

import com.hospitality.ai.exception.RateLimitExceededException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimiterService {

    private final int maxRequestsPerMinute;
    private final Map<String, Deque<Long>> requestTimestamps = new ConcurrentHashMap<>();

    public RateLimiterService(@Value("${ai.rate-limit.requests-per-minute:20}") int maxRequestsPerMinute) {
        this.maxRequestsPerMinute = Math.max(1, maxRequestsPerMinute);
    }

    public void checkAndRecord(String userKey) {
        String key = (userKey == null || userKey.isBlank()) ? "anonymous" : userKey;
        long now = Instant.now().toEpochMilli();
        long windowStart = now - 60_000L;

        Deque<Long> timestamps = requestTimestamps.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() < windowStart) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequestsPerMinute) {
                throw new RateLimitExceededException(
                        "Too many AI requests. Please wait a minute before sending another message.");
            }
            timestamps.addLast(now);
        }
    }
}
