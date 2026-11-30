package com.stockflow.security;

import com.stockflow.exception.AuthException;
import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuthRateLimiterTest {
    static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        @Override public Instant instant() { return now; }
        void advance(long seconds) { now = now.plusSeconds(seconds); }
    }

    @Test
    void ninthLoginForSameIpAndEmailIsRejectedUntilWindowExpires() {
        MutableClock clock = new MutableClock();
        AuthRateLimiter limiter = new AuthRateLimiter(clock);
        for (int i = 0; i < 8; i++) limiter.checkLogin("127.0.0.1", "Test@example.com");
        assertEquals(429, assertThrows(AuthException.class,
                () -> limiter.checkLogin("127.0.0.1", "test@example.com")).getStatus());
        assertDoesNotThrow(() -> limiter.checkLogin("127.0.0.2", "test@example.com"));
        clock.advance(60);
        assertDoesNotThrow(() -> limiter.checkLogin("127.0.0.1", "test@example.com"));
    }

    @Test
    void registrationLimitIsIndependent() {
        AuthRateLimiter limiter = new AuthRateLimiter(new MutableClock());
        for (int i = 0; i < 10; i++) limiter.checkRegister("127.0.0.1");
        assertEquals(429, assertThrows(AuthException.class,
                () -> limiter.checkRegister("127.0.0.1")).getStatus());
        assertDoesNotThrow(() -> limiter.checkLogin("127.0.0.1", "test@example.com"));
    }
}
