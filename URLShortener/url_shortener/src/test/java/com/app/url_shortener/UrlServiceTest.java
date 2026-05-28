package com.app.url_shortener;

import com.app.url_shortener.dtos.requests.ShortenRequest;
import com.app.url_shortener.dtos.responses.ShortenResponse;
import com.app.url_shortener.exceptions.UrlExpiredException;
import com.app.url_shortener.kafka.ClickEventProducer;
import com.app.url_shortener.kafka.KgsRefillProducer;
import com.app.url_shortener.models.UrlMapping;
import com.app.url_shortener.repositories.UrlRepository;
import com.app.url_shortener.services.CacheService;
import com.app.url_shortener.services.RateLimitService;
import com.app.url_shortener.services.UrlServiceImpl;
import com.app.url_shortener.utils.AliasValidator;
import com.app.url_shortener.utils.UrlValidator;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.util.InvalidUrlException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;


@Slf4j
@ExtendWith(MockitoExtension.class)
public class UrlServiceTest {

   @Mock
   private  UrlRepository urlRepository;
    @Mock
    private  CacheService cacheService;
    @Mock
    private  RateLimitService rateLimitService;
    @Mock
    private  ClickEventProducer clickEventProducer;
    @Mock
    private  KgsRefillProducer kgsRefillProducer;
    @Mock
    private  UrlValidator urlValidator;
    @Mock
    private  AliasValidator aliasValidator;
    @Mock
    private  RedisTemplate<String, String> redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private ListOperations<String, String> listOperations;
    @Mock
    private HttpServletRequest request;
    @InjectMocks
    private UrlServiceImpl  urlServiceImpl;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(urlServiceImpl, "poolKey", "kgs_pool");
        ReflectionTestUtils.setField(urlServiceImpl, "refillTriggerSize", 10);
    }

    @Nested
    @DisplayName("Url_Shortening Tests")
    class ShortenTests{
        @Test
        @DisplayName("Invalid Url Test - should throw a exception")
        void testInvalidUrl(){
            ShortenRequest req=new ShortenRequest("invalid",null,null,"key123");
            when(urlValidator.isValid(anyString())).thenReturn(false);
            assertThatThrownBy(()->urlServiceImpl.shorten(req)).isInstanceOf(InvalidUrlException.class);
        }

        @Test
        @DisplayName("Should use custom alias if provided")
        void testCustomAlias(){
            ShortenRequest req = new ShortenRequest("https://google.com", "my-alias", null, "key123");
            when(urlValidator.isValid(anyString())).thenReturn(true);
            when(aliasValidator.isValid("my-alias")).thenReturn(true);
            when(urlRepository.existsByShortCode("my-alias")).thenReturn(false);

            ShortenResponse resp = urlServiceImpl.shorten(req);

            assertThat(resp.getShortCode()).isEqualTo("my-alias");
            verify(urlRepository).save(any(UrlMapping.class));
            verify(cacheService).put(eq("my-alias"),eq("https://google.com"),any(Duration.class));
        }

        @Test
        @DisplayName("Test for no custom alias")
        void testWhenNoCustomAlias(){
            ShortenRequest req = new ShortenRequest("https://google.com", null, null, "key123");
            when(urlValidator.isValid(anyString())).thenReturn(true);
            when(redisTemplate.opsForList()).thenReturn(listOperations);
            when(listOperations.leftPop("kgs_pool")).thenReturn("ABCDEF123");
            when(listOperations.size("kgs_pool")).thenReturn(300L);

            ShortenResponse resp = urlServiceImpl.shorten(req);

            assertThat(resp.getShortCode()).isEqualTo("ABCDEF123");
            verify(urlRepository).save(any(UrlMapping.class));
            verify(kgsRefillProducer, never()).publishRefillEvent(anyInt());
        }
    }

    @Nested
    @DisplayName("Redirect Requests Tests")
    class RedirectRequestsTests{
        @Test
        @DisplayName("Redirect test using cache")
        void testCache(){
            when(cacheService.get("abc123")).thenReturn(Optional.of("https://google.com"));

            String result=urlServiceImpl.redirect("abc123",request);

            assertThat(result).isEqualTo("https://google.com");
            verifyNoInteractions(urlRepository);
            verify(clickEventProducer).publishAsync(any());
        }

        @Test
        @DisplayName("redirect should use DB")
        void redirect_cacheMiss_dbHit_updatesCache() {
            UrlMapping mapping = new UrlMapping("short123", "https://db.com", "key", Instant.now(), null, false, 0L);
            when(cacheService.get("short123")).thenReturn(Optional.empty());
            when(urlRepository.findByShortCodeAndIsDeletedFalse("short123")).thenReturn(Optional.of(mapping));

            String result = urlServiceImpl.redirect("short123", request);

            assertThat(result).isEqualTo("https://db.com");
            verify(cacheService).put(eq("short123"), eq("https://db.com"), any(Duration.class));
        }
        @Test
        @DisplayName("redirect() should throw exception if URL is expired")
        void redirect_expiredUrl_throwsException() {
            UrlMapping expired = new UrlMapping("old", "https://old.com", "key", Instant.now().minusSeconds(100), Instant.now().minusSeconds(10), false, 0L);
            when(cacheService.get("old")).thenReturn(Optional.empty());
            when(urlRepository.findByShortCodeAndIsDeletedFalse("old")).thenReturn(Optional.of(expired));

            assertThatThrownBy(() -> urlServiceImpl.redirect("old", request))
                    .isInstanceOf(UrlExpiredException.class);

            verify(cacheService).evict("old");
        }
        @Test
        @DisplayName("redirect() should not fail if Kafka producer fails (resilience check)")
        void redirect_kafkaFailure_stillReturnsUrl() {
            when(cacheService.get("short123")).thenReturn(Optional.of("https://example.com"));
            doThrow(new RuntimeException("Kafka Down")).when(clickEventProducer).publishAsync(any());

            String result = urlServiceImpl.redirect("short123", request);

            assertThat(result).isEqualTo("https://example.com");
        }
    }

    //Delete Tests
    @Test
    @DisplayName("delete() should mark as deleted and evict cache")
    void delete_validRequest_success() {
        UrlMapping mapping = new UrlMapping("abc", "url", "key123", Instant.now(), null, false, 0L);
        when(urlRepository.findByShortCodeAndApiDevKey("abc", "key123")).thenReturn(Optional.of(mapping));

        urlServiceImpl.delete("abc", "key123");

        assertThat(mapping.getDeleted()).isTrue();
        verify(urlRepository).save(mapping);
        verify(cacheService).evict("abc");
    }
}
