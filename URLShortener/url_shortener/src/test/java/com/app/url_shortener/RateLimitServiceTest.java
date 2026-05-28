package com.app.url_shortener;

import com.app.url_shortener.exceptions.RateLimitException;
import com.app.url_shortener.services.RateLimitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.test.util.ReflectionTestUtils;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitServiceTest {

    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private DefaultRedisScript<Long> rateLimitScript;
    @Mock private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(rateLimitService, "limit", 100);
        ReflectionTestUtils.setField(rateLimitService, "windowSecs", 60);
        ReflectionTestUtils.setField(rateLimitService, "ipLimit", 10);
    }

    @Test
    @DisplayName("checkApiKeyLimit() allows request when count is below limit")
    void checkApiKeyLimit_underLimit_doesNotThrow() {
        when(redisTemplate.execute(eq(rateLimitScript), anyList(), anyString()))
                .thenReturn(50L);

        rateLimitService.checkApiKeyLimit("test-api-key");
    }

    @Test
    @DisplayName("checkApiKeyLimit() throws RateLimitException when count exceeds limit")
    void checkApiKeyLimit_overLimit_throwsException() {
        when(redisTemplate.execute(eq(rateLimitScript), anyList(), anyString()))
                .thenReturn(101L);

        assertThatThrownBy(() -> rateLimitService.checkApiKeyLimit("test-api-key"))
                .isInstanceOf(RateLimitException.class);
    }

    @Test
    @DisplayName("getRemainingRequests() calculates correct value")
    void getRemainingRequests_returnsDifference() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("rl:api:key123")).thenReturn("30");

        long remaining = rateLimitService.getRemainingRequests("key123");

        assertThat(remaining).isEqualTo(70L);
    }

    @Test
    @DisplayName("isIpAllowed() returns true if IP count is low")
    void isIpAllowed_underLimit_returnsTrue() {
        when(redisTemplate.execute(eq(rateLimitScript), anyList(), anyString()))
                .thenReturn(5L);

        boolean allowed = rateLimitService.isIpAllowed("192.168.1.1");

        assertThat(allowed).isTrue();
    }

    @Test
    @DisplayName("isIpAllowed() returns false if IP count exceeds limit")
    void isIpAllowed_overLimit_returnsFalse() {
        when(redisTemplate.execute(eq(rateLimitScript), anyList(), anyString()))
                .thenReturn(11L);

        boolean allowed = rateLimitService.isIpAllowed("192.168.1.1");

        assertThat(allowed).isFalse();
    }
}