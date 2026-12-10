package com.leka.teashop.blog;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Allows at most {@code contact.tries.threshold} contact messages per client address within
 * {@code contact.tries.cooldown}. Keyed by IP (behind the proxy, taken from X-Forwarded-For),
 * not by session, so clearing cookies does not reset it.
 */
@Component
public class ContactRateLimiter {

    private static final int MAX_TRACKED_CLIENTS = 10_000;

    private final int threshold;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();

    @Autowired
    public ContactRateLimiter(@Value("${contact.tries.threshold}") int threshold,
                              @Value("${contact.tries.cooldown}") Duration window) {
        this(threshold, window, Clock.systemUTC());
    }

    ContactRateLimiter(int threshold, Duration window, Clock clock) {
        this.threshold = threshold;
        this.window = window;
        this.clock = clock;
    }

    public boolean tryAcquire(String clientKey) {
        Instant now = clock.instant();
        if (attempts.size() > MAX_TRACKED_CLIENTS) {
            evictExpired(now);
        }
        Deque<Instant> clientAttempts = attempts.computeIfAbsent(clientKey, key -> new ArrayDeque<>());
        synchronized (clientAttempts) {
            dropOlderThanWindow(clientAttempts, now);
            if (clientAttempts.size() >= threshold) {
                return false;
            }
            clientAttempts.addLast(now);
            return true;
        }
    }

    private void evictExpired(Instant now) {
        attempts.entrySet().removeIf(entry -> {
            synchronized (entry.getValue()) {
                dropOlderThanWindow(entry.getValue(), now);
                return entry.getValue().isEmpty();
            }
        });
    }

    private void dropOlderThanWindow(Deque<Instant> clientAttempts, Instant now) {
        Instant cutoff = now.minus(window);
        while (!clientAttempts.isEmpty() && clientAttempts.peekFirst().isBefore(cutoff)) {
            clientAttempts.removeFirst();
        }
    }
}
