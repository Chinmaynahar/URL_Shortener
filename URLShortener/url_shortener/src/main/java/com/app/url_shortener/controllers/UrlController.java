package com.app.url_shortener.controllers;

import com.app.url_shortener.dtos.requests.ShortenRequest;
import com.app.url_shortener.dtos.responses.ShortenResponse;
import com.app.url_shortener.services.UrlService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Slf4j
@RestController
public class UrlController {

    private final UrlService urlService;

    @Value("${app.redirect.cache-control-header}")
    private String cacheControlHeader;

    public UrlController(UrlService urlService) {
        this.urlService = urlService;
    }

    @PostMapping("/api/v1/shorten")
    public ResponseEntity<ShortenResponse> shorten(
            @Valid @RequestBody ShortenRequest request) {

        ShortenResponse response = urlService.shorten(request);
        log.info("Shortened: {} -> {}", response.getLongUrl(), response.getShortUrl());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
    @GetMapping("/{shortCode}")
    public ResponseEntity<Void> redirect(
            @PathVariable String shortCode,
            HttpServletRequest httpRequest) {

        String longUrl = urlService.redirect(shortCode, httpRequest);

        return ResponseEntity
                .status(HttpStatus.FOUND)
                .location(URI.create(longUrl))
                .header(HttpHeaders.CACHE_CONTROL, cacheControlHeader) // prevent browser/CDN caching
                .build();
    }

    @DeleteMapping("/api/v1/urls/{shortCode}")
    public ResponseEntity<Void> delete(
            @PathVariable String shortCode,
            @RequestHeader("X-Api-Key") String apiDevKey) {

        urlService.delete(shortCode, apiDevKey);
        return ResponseEntity.noContent().build();
    }
    @GetMapping("/api/v1/urls/{shortCode}")
    public ResponseEntity<ShortenResponse> getInfo(
            @PathVariable String shortCode) {
        return ResponseEntity.ok(urlService.getInfo(shortCode));
    }
}