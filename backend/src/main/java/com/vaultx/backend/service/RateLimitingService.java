package com.vaultx.backend.service;

import com.vaultx.backend.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimitingService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String LIMIT_PREFIX = "rate:limit:tx:";

    public void checkRateLimit(String key, int maxRequests, int durationSeconds) {
        String redisKey = LIMIT_PREFIX + key;

        Long count = redisTemplate.opsForValue().increment(redisKey);

        if (count == null) {
            throw new IllegalStateException("Redis count increment returned null");
        }

        if (count == 1) {
            redisTemplate.expire(redisKey, durationSeconds, TimeUnit.SECONDS);
        }

        if (count > maxRequests) {
            log.warn("Rate limit exceeded for key: {}. Count: {}, Limit: {}", key, count, maxRequests);
            throw new BadRequestException("Too many operations. Rate limit exceeded. Try again in " + durationSeconds + " seconds.");
        }
    }
}
