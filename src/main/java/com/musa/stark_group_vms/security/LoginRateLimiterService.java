package com.musa.stark_group_vms.security;

import com.musa.stark_group_vms.exception.TooManyRequestsException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginRateLimiterService {

    private final SecurityProperties securityProperties;
    private final Map<String, Deque<Instant>> attemptsByClient = new ConcurrentHashMap<>();

    public LoginRateLimiterService(SecurityProperties securityProperties) {
        this.securityProperties = securityProperties;
    }

    public void checkRateLimit(String clientKey) {
        String key = (clientKey == null || clientKey.isBlank()) ? "unknown" : clientKey.trim();
        Instant now = Instant.now();
        long windowSeconds = Math.max(1L, securityProperties.getAuth().getRateLimitWindowSeconds());
        int maxAttempts = Math.max(1, securityProperties.getAuth().getRateLimitMaxAttempts());
        Instant cutoff = now.minusSeconds(windowSeconds);

        Deque<Instant> timestamps = attemptsByClient.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxAttempts) {
                throw new TooManyRequestsException("Too many login attempts. Please try again later.");
            }
            timestamps.addLast(now);
        }
    }

    public void reset() {
        attemptsByClient.clear();
    }
}
