package com.vaultx.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class OtpService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

    private static final String OTP_PREFIX = "otp:";

    public String generateOtp(String key, int length, int durationSeconds) {
        StringBuilder otp = new StringBuilder();
        for (int i = 0; i < length; i++) {
            otp.append(secureRandom.nextInt(10));
        }

        String redisKey = OTP_PREFIX + key;
        redisTemplate.opsForValue().set(redisKey, otp.toString(), durationSeconds, TimeUnit.SECONDS);
        log.info("OTP generated for key: {} (expires in {}s)", key, durationSeconds);
        return otp.toString();
    }

    public boolean validateOtp(String key, String code) {
        String redisKey = OTP_PREFIX + key;
        String savedOtp = (String) redisTemplate.opsForValue().get(redisKey);

        if (savedOtp != null && savedOtp.equals(code)) {
            redisTemplate.delete(redisKey);
            log.info("OTP validated successfully and evicted for key: {}", key);
            return true;
        }

        log.warn("Invalid or expired OTP verification attempt for key: {}", key);
        return false;
    }
}
