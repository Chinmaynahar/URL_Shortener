package com.Url_Shortener.AnalyticsService.controller;

import com.Url_Shortener.AnalyticsService.dto.response.AnalyticsResponseDto;
import com.Url_Shortener.AnalyticsService.model.ClickEvent;
import com.Url_Shortener.AnalyticsService.repository.ClickEventRepository;
import com.Url_Shortener.AnalyticsService.service.AnalyticsService;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final AnalyticsService     analyticsService;
    private final ClickEventRepository clickEventRepository;

    public AnalyticsController(AnalyticsService analyticsService, ClickEventRepository clickEventRepository) {
        this.analyticsService = analyticsService;
        this.clickEventRepository = clickEventRepository;
    }
    @GetMapping("/{shortCode}")
    public ResponseEntity<AnalyticsResponseDto> getStats(@PathVariable String shortCode) {
        return ResponseEntity.ok(analyticsService.getStats(shortCode));
    }

    @GetMapping("/{shortCode}/clicks")
    public ResponseEntity<List<ClickEvent>> getClickHistory(
            @PathVariable String shortCode,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "20") int size) {
        int safeSize = Math.min(size, 100);

        List<ClickEvent> events = clickEventRepository
                .findByShortCodeOrderByTimestampDesc(
                        shortCode, PageRequest.of(page, safeSize));

        return ResponseEntity.ok(events);
    }
    @GetMapping("/{shortCode}/count")
    public ResponseEntity<Long> getCount(@PathVariable String shortCode) {
        return ResponseEntity.ok(analyticsService.getClickCount(shortCode));
    }

    @GetMapping("/{shortCode}/hours")
    public ResponseEntity<AnalyticsResponseDto> getClicksInSpecifiedHours(@PathVariable String shortCode,@RequestParam(defaultValue = "24")int hours) {
        return ResponseEntity.ok(analyticsService.getClicksInNHours(shortCode,hours));
    }
}