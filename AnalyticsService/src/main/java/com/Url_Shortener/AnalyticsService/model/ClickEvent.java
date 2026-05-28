package com.Url_Shortener.AnalyticsService.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "clicks")
public class ClickEvent {
    @Id
    private String id;
    @Indexed
    private String shortCode;
    private String longUrl;

    @Indexed
    private Instant timestamp;

    private String ipAddress;

    //browser info
    private String userAgent;

    //redirected source link or null if directly searched
    private String referer;

    public ClickEvent(String shortCode, String longUrl, Instant timestamp, String ipAddress, String userAgent, String referer) {
        this.shortCode = shortCode;
        this.longUrl = longUrl;
        this.timestamp = timestamp;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
        this.referer = referer;

    }

    public ClickEvent() {
    }

    public String getShortCode() {
        return shortCode;
    }

    public void setShortCode(String shortCode) {
        this.shortCode = shortCode;
    }

    public String getLongUrl() {
        return longUrl;
    }

    public void setLongUrl(String longUrl) {
        this.longUrl = longUrl;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    public String getReferer() {
        return referer;
    }

    public void setReferer(String referer) {
        this.referer = referer;
    }

}
