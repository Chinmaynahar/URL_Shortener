package com.Url_Shortener.AnalyticsService.dto.response;

import com.Url_Shortener.AnalyticsService.model.ClickEvent;

import java.util.List;

public class AnalyticsResponseDto {
    private String shortCode;

    private long totalClicks;

    private long clicksLastNHours;

    private List<ClickEvent> recentEvents;

    public AnalyticsResponseDto(String shortCode, long totalClicks, long clicksLastNHours, List<ClickEvent> recentEvents) {
        this.shortCode = shortCode;
        this.totalClicks = totalClicks;
        this.clicksLastNHours = clicksLastNHours;
        this.recentEvents = recentEvents;
    }

    public AnalyticsResponseDto(String shortCode, long clicksLastNHours) {
        this.shortCode = shortCode;
        this.clicksLastNHours = clicksLastNHours;
    }

    public String getShortCode() {
        return shortCode;
    }

    public void setShortCode(String shortCode) {
        this.shortCode = shortCode;
    }

    public long getTotalClicks() {
        return totalClicks;
    }

    public void setTotalClicks(long totalClicks) {
        this.totalClicks = totalClicks;
    }

    public long getClicksLastNHours() {
        return clicksLastNHours;
    }

    public void setClicksLastNHours(long clicksLastNHours) {
        this.clicksLastNHours = clicksLastNHours;
    }

    public List<ClickEvent> getRecentEvents() {
        return recentEvents;
    }

    public void setRecentEvents(List<ClickEvent> recentEvents) {
        this.recentEvents = recentEvents;
    }
}
