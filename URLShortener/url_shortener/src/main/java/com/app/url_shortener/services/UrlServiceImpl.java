package com.app.url_shortener.services;


import com.app.url_shortener.dtos.requests.ShortenRequest;
import com.app.url_shortener.dtos.responses.ShortenResponse;
import com.app.url_shortener.exceptions.*;
import com.app.url_shortener.kafka.ClickEventProducer;
import com.app.url_shortener.kafka.KgsRefillProducer;
import com.app.url_shortener.models.ClickEvent;
import com.app.url_shortener.models.UrlMapping;
import com.app.url_shortener.repositories.UrlRepository;
import com.app.url_shortener.utils.AliasValidator;
import com.app.url_shortener.utils.UrlValidator;
import jakarta.servlet.http.HttpServletRequest;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.InvalidUrlException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Core implementation of UrlService.
 * Shorten flow
 *  1. Validate the long URL
 *  2. Check rate limit for the API key
 *  3. Resolve short code: custom alias OR pop from KGS Redis pool
 *  4. Save UrlMapping to MongoDB
 *  5. Populate both cache layers
 *  6. Return ShortenResponse
 * Redirect flow
 *  1. L1 cache (Caffeine) lookup
 *  2. L2 cache (Redis) lookup
 *  3. MongoDB fallback
 *  4. Expiry check
 *  5. Async publish ClickEvent
 *  6. Return long URL
 */
@Slf4j
@Service
public class UrlServiceImpl implements UrlService {

    private final UrlRepository      urlRepository;
    private final CacheService       cacheService;
    private final RateLimitService   rateLimitService;
    private final ClickEventProducer clickEventProducer;
    private final KgsRefillProducer  kgsRefillProducer;
    private final UrlValidator       urlValidator;
    private final AliasValidator     aliasValidator;
    private final RedisTemplate<String, String> redisTemplate;

    @Value("${app.kgs.poolRedisKey}")
    private String poolKey;
    @Value("${app.kgs.refill-trigger-size}")
    private int refillTriggerSize;

    public UrlServiceImpl(UrlRepository urlRepository, CacheService cacheService, RateLimitService rateLimitService, ClickEventProducer clickEventProducer, KgsRefillProducer kgsRefillProducer, UrlValidator urlValidator, AliasValidator aliasValidator, RedisTemplate<String, String> redisTemplate) {
        this.urlRepository = urlRepository;
        this.cacheService = cacheService;
        this.rateLimitService = rateLimitService;
        this.clickEventProducer = clickEventProducer;
        this.kgsRefillProducer = kgsRefillProducer;
        this.urlValidator = urlValidator;
        this.aliasValidator = aliasValidator;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    @Override
    public ShortenResponse shorten(ShortenRequest request) {
        if (!urlValidator.isValid(request.getLongUrl())) {
            throw new InvalidUrlException("Invalid URL: " + request.getLongUrl());
        }
        rateLimitService.checkApiKeyLimit(request.getApiDevKey());
        String shortCode = resolveShortCode(request);
        Instant createdAt = Instant.now();
        Instant expiresAt = resolveExpiry(request, createdAt);
        UrlMapping mapping = new UrlMapping(shortCode,request.getLongUrl(),request.getApiDevKey(),createdAt,expiresAt,false,0L);
        urlRepository.save(mapping);
        log.info("URL shortened: shortCode={}, apiDevKey={}", shortCode, request.getApiDevKey());
        Duration ttl = Duration.between(createdAt, expiresAt);
        cacheService.put(shortCode, request.getLongUrl(), ttl);
        String shortUrl = "short.ly" + "/" + shortCode;
        return new ShortenResponse(shortUrl,shortCode,request.getLongUrl(),expiresAt,createdAt);
    }
    @Transactional
    @Override
    public String redirect(String shortCode, HttpServletRequest httpRequest) {
        Optional<String> cached = cacheService.get(shortCode);
        String longUrl;
        if (cached.isPresent()) {
            longUrl = cached.get();
            log.debug("Redirect via cache: shortCode={}", shortCode);
        } else {
            UrlMapping mapping = urlRepository
                    .findByShortCodeAndIsDeletedFalse(shortCode)
                    .orElseThrow(() -> new UrlNotFoundException(shortCode));
            if (mapping.getExpiresAt() != null && Instant.now().isAfter(mapping.getExpiresAt())) {
                cacheService.evict(shortCode);
                throw new UrlExpiredException(shortCode);
            }
            longUrl = mapping.getLongUrl();
            Duration ttl = mapping.getExpiresAt() != null
                    ? Duration.between(Instant.now(), mapping.getExpiresAt())
                    : Duration.ofDays(30);
            cacheService.put(shortCode, longUrl, ttl);
        }
        try {
            ClickEvent event = buildClickEvent(shortCode, longUrl, httpRequest);
            clickEventProducer.publishAsync(event);
        } catch (Exception e) {
            log.warn("Failed to publish click event for shortCode={}: {}", shortCode, e.getMessage());
        }
        return longUrl;
    }


    @Override
    public ShortenResponse getInfo(String shortCode) {
        UrlMapping mapping = urlRepository
                .findByShortCodeAndIsDeletedFalse(shortCode)
                .orElseThrow(() -> new UrlNotFoundException(shortCode));

        String shortUrl = "short.ly" + "/" + shortCode;
        return new ShortenResponse(shortUrl,mapping.getShortCode(),mapping.getLongUrl(),mapping.getExpiresAt(),mapping.getCreatedAt());
    }

    @Transactional
    @Override
    public void delete(String shortCode, String apiDevKey) {
        UrlMapping mapping = urlRepository
                .findByShortCodeAndApiDevKey(shortCode, apiDevKey)
                .orElseThrow(() -> new UrlNotFoundException(shortCode));
        mapping.setDeleted(true);
        urlRepository.save(mapping);
        cacheService.evict(shortCode);
        log.info("URL soft-deleted: shortCode={}, apiDevKey={}", shortCode, apiDevKey);
    }

    private String resolveShortCode(ShortenRequest request) {
        String customAlias = request.getCustomAlias();

        if (customAlias != null && !customAlias.isBlank()) {
            if (!aliasValidator.isValid(customAlias)) {
                throw new InvalidAliasException(customAlias);
            }
            if (urlRepository.existsByShortCode(customAlias)) {
                throw new AliasTakenException(customAlias);
            }
            return customAlias;
        }
        String kgsKey  = redisTemplate.opsForList().leftPop(poolKey);

        if (kgsKey != null) {
            Long poolSize = redisTemplate.opsForList().size(poolKey);
            if (poolSize != null && poolSize < refillTriggerSize) {
                log.info("KGS pool low (size={}), publishing refill event", poolSize);
                kgsRefillProducer.publishRefillEvent(1000);
            }
            return kgsKey;
        }
        log.warn("KGS pool empty, generating fallback key inline");
        kgsRefillProducer.publishRefillEvent(2000);
        return generateFallbackKey();
    }

    private String generateFallbackKey() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String candidate = UUID.randomUUID()
                    .toString()
                    .replace("-", "")
                    .substring(0, 8);
            if (!urlRepository.existsByShortCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique short code after 5 attempts");
    }

    private Instant resolveExpiry(ShortenRequest request, Instant createdAt) {
        if (request.getExpiresInMinutes() != null) {
            return createdAt.plusSeconds(request.getExpiresInMinutes() * 60);
        }
        return createdAt.plusSeconds(
                (long) 30 * 86400
        );
    }

    private ClickEvent buildClickEvent(String shortCode, String longUrl, HttpServletRequest httpRequest) {
        String ip = httpRequest.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) {
            ip = httpRequest.getRemoteAddr();
        } else {
            ip = ip.split(",")[0].trim();
        }
        return new ClickEvent(shortCode,longUrl,Instant.now(),ip,httpRequest.getHeader("User-Agent"),httpRequest.getHeader("Referer"));
    }
}