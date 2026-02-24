package com.careeragent.common.security;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RateLimitingService {

    private final StringRedisTemplate redisTemplate;

    private static final String RATE_LIMIT_PREFIX = "rate_limit:";
    private static final int MAX_REQUESTS_PER_MINUTE = 60;
    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final Duration BLOCK_DURATION = Duration.ofMinutes(15);

    public boolean isAllowed(String key, int maxRequests, Duration window) {
        String redisKey = RATE_LIMIT_PREFIX + key;
        
        Long currentCount = redisTemplate.opsForValue().increment(redisKey);
        
        if (currentCount != null && currentCount == 1) {
            redisTemplate.expire(redisKey, window.getSeconds(), TimeUnit.SECONDS);
        }
        
        return currentCount != null && currentCount <= maxRequests;
    }

    public boolean isLoginAllowed(String email) {
        String key = "login_attempts:" + email;
        Long attempts = redisTemplate.opsForValue().increment(key);
        
        if (attempts != null && attempts == 1) {
            redisTemplate.expire(key, BLOCK_DURATION.getSeconds(), TimeUnit.SECONDS);
        }
        
        return attempts != null && attempts <= MAX_LOGIN_ATTEMPTS;
    }

    public void resetLoginAttempts(String email) {
        String key = "login_attempts:" + email;
        redisTemplate.delete(key);
    }

    public boolean isGeneralRequestAllowed(String identifier) {
        return isAllowed(identifier, MAX_REQUESTS_PER_MINUTE, Duration.ofMinutes(1));
    }

    public void recordRequest(String identifier) {
        String key = RATE_LIMIT_PREFIX + identifier;
        redisTemplate.opsForValue().increment(key);
    }
}
