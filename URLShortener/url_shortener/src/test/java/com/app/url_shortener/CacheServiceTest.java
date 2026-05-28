package com.app.url_shortener;

import com.app.url_shortener.services.CacheService;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@Slf4j
@ExtendWith(MockitoExtension.class)
class CacheServiceTest {

    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private CacheManager                  cacheManager;
    @Mock private Cache                         caffeineCache;
    @Mock private Cache.ValueWrapper            valueWrapper;
    @Mock private ValueOperations<String, String> valueOps;

    private CacheService cacheService;

    @BeforeEach
    void setup() {
        cacheService = new CacheService(redisTemplate, cacheManager);
    }

    @Test
    @DisplayName("get() returns value from Caffeine (L1) without touching Redis")
    void get_caffeineHit_skipsRedis() {
        when(cacheManager.getCache("urls")).thenReturn(caffeineCache);
        when(caffeineCache.get("aB3kZ9")).thenReturn(valueWrapper);
        when(valueWrapper.get()).thenReturn("https://example.com");

        Optional<String> result = cacheService.get("aB3kZ9");

        assertThat(result).contains("https://example.com");
        verifyNoInteractions(valueOps); // Redis not touched
    }

    @Test
    @DisplayName("get() falls back to Redis when Caffeine misses, then backfills Caffeine")
    void get_caffeineMissRedisHit_backfillsCaffeine() {
        when(cacheManager.getCache("urls")).thenReturn(caffeineCache);
        when(caffeineCache.get("aB3kZ9")).thenReturn(null);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("url:aB3kZ9")).thenReturn("https://example.com");

        Optional<String> result = cacheService.get("aB3kZ9");

        assertThat(result).contains("https://example.com");
        verify(caffeineCache).put("aB3kZ9", "https://example.com");
    }

    @Test
    @DisplayName("get() returns empty when both Caffeine and Redis miss")
    void get_bothMiss_returnsEmpty() {
        when(cacheManager.getCache("urls")).thenReturn(caffeineCache);
        when(caffeineCache.get("aB3kZ9")).thenReturn(null);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("url:aB3kZ9")).thenReturn(null);

        Optional<String> result = cacheService.get("aB3kZ9");

        assertThat(result).isEmpty();
    }

    @DisplayName("put() writes to both Redis and Caffeine")
    @Test
    void put_writesBothLayers() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(cacheManager.getCache("urls")).thenReturn(caffeineCache);

        cacheService.put("aB3kZ9", "https://example.com", Duration.ofHours(1));

        verify(valueOps).set("url:aB3kZ9", "https://example.com", Duration.ofHours(1));
        verify(caffeineCache).put("aB3kZ9", "https://example.com");
    }

    @Test
    @DisplayName("evict() removes from both Redis and Caffeine")
    void evict_removesBothLayers() {
        when(cacheManager.getCache("urls")).thenReturn(caffeineCache);

        cacheService.evict("aB3kZ9");

        verify(caffeineCache).evict("aB3kZ9");
        verify(redisTemplate).delete("url:aB3kZ9");
    }
}