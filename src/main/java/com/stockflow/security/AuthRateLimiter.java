package com.stockflow.security;

import com.stockflow.exception.AuthException;
import java.time.Clock;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class AuthRateLimiter {
    private static final long WINDOW_SECONDS = 60;
    private static final int MAX_BUCKETS = 10000;
    private final Clock clock;
    private final Map<String, Bucket> buckets = new HashMap<>();
    private record Bucket(long expires, int count) {}

    public AuthRateLimiter() { this(Clock.systemUTC()); }
    AuthRateLimiter(Clock clock) { this.clock = clock; }

    public synchronized void checkLogin(String ip, String email) {
        long now = clock.instant().getEpochSecond();
        consume("login-ip:" + ip, 60, now);
        consume("login-pair:" + ip + ":" + email.trim().toLowerCase(Locale.ROOT), 8, now);
    }

    public synchronized void checkRegister(String ip) {
        consume("register-ip:" + ip, 10, clock.instant().getEpochSecond());
    }

    private void consume(String key, int limit, long now) {
        if (buckets.size() >= MAX_BUCKETS) {
            buckets.entrySet().removeIf(entry -> entry.getValue().expires() <= now);
        }
        Bucket old = buckets.get(key);
        if (old == null && buckets.size() >= MAX_BUCKETS) reject();
        if (old == null || old.expires() <= now) old = new Bucket(now + WINDOW_SECONDS, 0);
        if (old.count() >= limit) reject();
        buckets.put(key, new Bucket(old.expires(), old.count() + 1));
    }

    private void reject() {
        throw new AuthException(429, "Too many attempts. Wait one minute and try again.");
    }
}
