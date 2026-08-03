package com.vaultx.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class CacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String PROFILE_PREFIX = "cache:profile:";
    private static final String DASHBOARD_PREFIX = "cache:dashboard:";

    public void cacheProfile(String email, Object profile) {
        String key = PROFILE_PREFIX + email;
        redisTemplate.opsForValue().set(key, profile, 15, TimeUnit.MINUTES);
        log.debug("Profile cached for: {}", email);
    }

    public Object getProfile(String email) {
        String key = PROFILE_PREFIX + email;
        return redisTemplate.opsForValue().get(key);
    }

    public void evictProfile(String email) {
        String key = PROFILE_PREFIX + email;
        redisTemplate.delete(key);
        log.debug("Profile cache evicted for: {}", email);
    }

    public void cacheDashboard(String email, Object data) {
        String key = DASHBOARD_PREFIX + email;
        redisTemplate.opsForValue().set(key, data, 5, TimeUnit.MINUTES);
        log.debug("Dashboard cached for: {}", email);
    }

    public Object getDashboard(String email) {
        String key = DASHBOARD_PREFIX + email;
        return redisTemplate.opsForValue().get(key);
    }

    public void evictDashboard(String email) {
        String key = DASHBOARD_PREFIX + email;
        redisTemplate.delete(key);
        log.debug("Dashboard cache evicted for: {}", email);
    }
}
