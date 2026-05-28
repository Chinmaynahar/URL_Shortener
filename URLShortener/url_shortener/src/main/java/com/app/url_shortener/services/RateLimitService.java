package com.app.url_shortener.services;

import com.app.url_shortener.exceptions.RateLimitException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Objects;

@Slf4j
@Service
public class RateLimitService {

    private final RedisTemplate<String, String> redisTemplate;
    private final DefaultRedisScript<Long> rateLimitScript;

    @Value("${app.rate-limit.max-requests-per-minute}")
    private int limit;
    @Value("${app.rate-limit.windowSeconds}")
    private int windowSecs;
    @Value("${app.rate-limit.max-redirects-per-minute-per-ip}")
    private int ipLimit;

    public RateLimitService(RedisTemplate<String, String> redisTemplate, DefaultRedisScript<Long> rateLimitScript) {
        this.redisTemplate = redisTemplate;
        this.rateLimitScript = rateLimitScript;
    }

    public void checkApiKeyLimit(String apiDevKey) {
        String key = buildApiKey(apiDevKey);
        long count = executeScript(key, windowSecs);

        log.debug("Rate limit check – apiDevKey={}, count={}, limit={}", apiDevKey, count, limit);

        if (count > limit) {
            log.warn("Rate limit EXCEEDED for apiDevKey={}, count={}", apiDevKey, count);
//            for testing comment it
//            throw new RateLimitException(apiDevKey);
        }
    }

    public long getRemainingRequests(String apiDevKey) {
        String key = buildApiKey(apiDevKey);

        long current = redisTemplate.opsForValue().get(key) != null
                ? Long.parseLong(Objects.requireNonNull(redisTemplate.opsForValue().get(key)))
                : 0L;

        return Math.max(0, limit - current);
    }

    public boolean isIpAllowed(String ipAddress) {

        String key = buildIpKey(ipAddress);
        long count = executeScript(key, windowSecs);

        if (count > ipLimit) {
            log.warn("IP rate limit exceeded – ip={}, count={}", ipAddress, count);
            return false;
        }
        return true;
    }

    private long executeScript(String key, int windowSeconds) {
        Long result = redisTemplate.execute(
                rateLimitScript,
                Collections.singletonList(key),
                String.valueOf(windowSeconds)
        );
        return result != null ? result : 0L;
    }

    /** Key format: "rl:api:{apiDevKey}" */
    private String buildApiKey(String apiDevKey) {
        return "rl:api:" + apiDevKey;
    }

    /** Key format: "rl:ip:{ipAddress}" */
    private String buildIpKey(String ipAddress) {
        return "rl:ip:" + ipAddress;
    }
}