package com.app.url_shortener.filters;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.app.url_shortener.dtos.responses.ErrorResponse;
import com.app.url_shortener.exceptions.RateLimitException;
import com.app.url_shortener.services.RateLimitService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;


import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

@Slf4j
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService rateLimitService;
    private final ObjectMapper     objectMapper;

    @Value("${app.rate-limit.max-requests-per-minute}")
    private int limit;

    public RateLimitFilter(RateLimitService rateLimitService, ObjectMapper objectMapper) {
        this.rateLimitService = rateLimitService;
        this.objectMapper = objectMapper;
    }


    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest  request,
             @NonNull HttpServletResponse response,
             @NonNull FilterChain         chain)
            throws ServletException, IOException {

        String path   = request.getRequestURI();
        String method = request.getMethod();

        if (isExcluded(path)) {
            chain.doFilter(request, response);
            return;
        }
        if ("GET".equalsIgnoreCase(method) && !path.startsWith("/api/")) {
            String ip = extractIp(request);
            if (!rateLimitService.isIpAllowed(ip)) {
//                writeError(response, request, HttpStatus.TOO_MANY_REQUESTS,
//                        "Too many redirects from this IP"); return;
//                if only warning for testing
                log.warn("IP throttle soft-hit: ip={}, path={}", ip, path);
            }
        }

        if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/")) {
            String apiKey = request.getHeader("X-Api-Key");
            log.info("Filter received API Key: [{}] from path: {}", apiKey, path);
            if (apiKey == null || apiKey.isBlank()) {
                writeError(response, request, HttpStatus.UNAUTHORIZED,
                        "X-Api-Key header is required");
                return;
            }

            try {
                rateLimitService.checkApiKeyLimit(apiKey);

                long remaining = rateLimitService.getRemainingRequests(apiKey);
                response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));
                response.setHeader("X-RateLimit-Limit",     String.valueOf(limit));

            } catch (RateLimitException ex) {
                writeError(response, request, HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
                return;
            }
        }

        chain.doFilter(request, response);
    }


    private boolean isExcluded(String path) {
        return path.startsWith("/actuator");
    }

    private String extractIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private void writeError(HttpServletResponse response,
                            HttpServletRequest  request,
                            HttpStatus          status,
                            String              message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        ErrorResponse body = new ErrorResponse(status.value(),status.getReasonPhrase(),message,request.getRequestURI(),Instant.now());
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}