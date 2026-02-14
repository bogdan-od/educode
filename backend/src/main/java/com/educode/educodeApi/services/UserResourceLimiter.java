package com.educode.educodeApi.services;

import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class UserResourceLimiter {
    private final ConcurrentHashMap<Long, AtomicInteger> userActiveContainers = new ConcurrentHashMap<>();
    private final int MAX_CONTAINERS_PER_USER = 5;

    public boolean tryAcquireContainer(Long userId) {
        AtomicInteger count = userActiveContainers.computeIfAbsent(userId, k -> new AtomicInteger(0));
        return count.getAndIncrement() < MAX_CONTAINERS_PER_USER;
    }

    public void releaseContainer(Long userId) {
        AtomicInteger count = userActiveContainers.get(userId);
        if (count != null) {
            count.decrementAndGet();
        }
    }
}
