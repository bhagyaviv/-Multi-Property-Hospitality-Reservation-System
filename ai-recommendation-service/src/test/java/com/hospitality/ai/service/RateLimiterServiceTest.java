package com.hospitality.ai.service;

import com.hospitality.ai.exception.RateLimitExceededException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimiterServiceTest {

    @Test
    void enforcesPerUserRateLimit() {
        RateLimiterService limiter = new RateLimiterService(2);

        assertThatCode(() -> limiter.checkAndRecord("user-1")).doesNotThrowAnyException();
        assertThatCode(() -> limiter.checkAndRecord("user-1")).doesNotThrowAnyException();
        assertThatThrownBy(() -> limiter.checkAndRecord("user-1"))
                .isInstanceOf(RateLimitExceededException.class);
        assertThatCode(() -> limiter.checkAndRecord("user-2")).doesNotThrowAnyException();
    }
}
