package com.app.url_shortener.controllers;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.stats.CacheStats;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;


 //GET /api/v1/health/kgs    → KGS pool size in Redis
 //GET /api/v1/health/cache  → Caffeine hit/miss stats
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private final RedisTemplate<String, String> redisTemplate;
    private final CacheManager                  cacheManager;

    @Value("${app.kgs.poolRedisKey}")
    private String poolKey;
    @Value("${app.kgs.pool-min-size}")
    private int kgsPoolMinSize;
    @Value("${app.kgs.refill-trigger-size}")
    private int refillTriggerSize;

     public HealthController(RedisTemplate<String, String> redisTemplate, CacheManager cacheManager) {
         this.redisTemplate = redisTemplate;
         this.cacheManager = cacheManager;
     }

    @GetMapping("/kgs")
    public ResponseEntity<Map<String, Object>> kgsHealth() {
        Long poolSize  = redisTemplate.opsForList().size(poolKey);
        Map<String, Object> result = new HashMap<>();
        result.put("poolSize",          poolSize != null ? poolSize : 0);
        result.put("minSize",kgsPoolMinSize);
        result.put("refillTriggerSize",refillTriggerSize);
        result.put("status",poolSize != null && poolSize > kgsPoolMinSize ? "HEALTHY" : "LOW");
        return ResponseEntity.ok(result);
    }
    @GetMapping("/cache")
    public ResponseEntity<Map<String, Object>> cacheHealth() {
        Map<String, Object> result = new HashMap<>();

        org.springframework.cache.Cache springCache = cacheManager.getCache("urls");
        if (springCache instanceof CaffeineCache caffeineCache) {
            Cache<Object, Object> nativeCache = caffeineCache.getNativeCache();
            CacheStats stats = nativeCache.stats();

            result.put("estimatedSize",   nativeCache.estimatedSize());
            result.put("hitCount",        stats.hitCount());
            result.put("missCount",       stats.missCount());
            result.put("hitRate",         String.format("%.2f%%", stats.hitRate() * 100));
            result.put("evictionCount",   stats.evictionCount());
        } else {
            result.put("error", "Caffeine cache not available");
        }

        try {
            redisTemplate.opsForValue().get("__ping__");
            result.put("redisStatus", "UP");
        } catch (Exception e) {
            result.put("redisStatus", "DOWN");
            result.put("redisError", e.getMessage());
        }

        return ResponseEntity.ok(result);
    }
}