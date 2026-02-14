package com.educode.educodeApi.services;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class LoginAttemptService {
    private final ConcurrentHashMap<String, AtomicInteger> attemptsCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> lockoutCache = new ConcurrentHashMap<>();
    private static final int MAX_ATTEMPTS = 5;
    private static final long LOCKOUT_DURATION = TimeUnit.MINUTES.toMillis(15);

    public void loginSucceeded(String key) {
        attemptsCache.remove(key);
        lockoutCache.remove(key);
    }

    public void loginFailed(String key) {
        attemptsCache.computeIfAbsent(key, k -> new AtomicInteger(0)).incrementAndGet();
        if (attemptsCache.get(key).get() >= MAX_ATTEMPTS) {
            lockoutCache.put(key, System.currentTimeMillis());
        }
    }

    public boolean isBlocked(String key) {
        Long lockoutTime = lockoutCache.get(key);
        if (lockoutTime == null) return false;

        if (System.currentTimeMillis() - lockoutTime > LOCKOUT_DURATION) {
            attemptsCache.remove(key);
            lockoutCache.remove(key);
            return false;
        }
        return true;
    }
}
