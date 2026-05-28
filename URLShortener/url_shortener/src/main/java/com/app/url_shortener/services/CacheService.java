package com.app.url_shortener.services;


import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Optional;

@Slf4j
@Service
public class CacheService {

    private static final String CACHE_NAME       = "urls";
    private static final String REDIS_KEY_PREFIX = "url:";

    private final RedisTemplate<String, String> redisTemplate;
    private final CacheManager cacheManager;

    @Value("${app.url.defaultExpiryDays}")
    private int defaultExpiryDays;

    public CacheService(RedisTemplate<String, String> redisTemplate, CacheManager cacheManager) {
        this.redisTemplate = redisTemplate;
        this.cacheManager = cacheManager;
    }
    public Optional<String> get(String shortCode) {
        Cache caffeineCache = cacheManager.getCache(CACHE_NAME);
        if (caffeineCache != null) {
            Cache.ValueWrapper wrapped = caffeineCache.get(shortCode);
            if (wrapped != null) {
                log.debug("Cache HIT (L1-Caffeine) for shortCode={}", shortCode);
                return Optional.ofNullable((String) wrapped.get());
            }
        }
        String redisKey = REDIS_KEY_PREFIX + shortCode;
        String longUrl = redisTemplate.opsForValue().get(redisKey);
        if (longUrl != null) {
            log.debug("Cache HIT (L2-Redis) for shortCode={}", shortCode);
            if (caffeineCache != null) {
                caffeineCache.put(shortCode, longUrl);
            }
            return Optional.of(longUrl);
        }
        log.debug("Cache MISS for shortCode={}", shortCode);
        return Optional.empty();
    }
    @Transactional
    public void put(String shortCode, String longUrl, Duration ttl) {
        String redisKey = REDIS_KEY_PREFIX + shortCode;
        if (ttl != null && !ttl.isZero() && !ttl.isNegative()) {
            redisTemplate.opsForValue().set(redisKey, longUrl, ttl);
        } else {
            redisTemplate.opsForValue().set(redisKey, longUrl, Duration.ofDays(defaultExpiryDays));//month
        }
        Cache caffeineCache = cacheManager.getCache(CACHE_NAME);
        if (caffeineCache != null) {
            caffeineCache.put(shortCode, longUrl);
        }
        log.debug("Cache PUT for shortCode={}, ttl={}", shortCode, ttl);
    }
    @Transactional
    public void evict(String shortCode) {
        Cache caffeineCache = cacheManager.getCache(CACHE_NAME);
        if (caffeineCache != null) {
            caffeineCache.evict(shortCode);
        }
        redisTemplate.delete(REDIS_KEY_PREFIX + shortCode);
        log.debug("Cache EVICT for shortCode={}", shortCode);
    }
}