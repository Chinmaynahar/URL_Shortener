package com.app.url_shortener.models;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;


import java.time.Instant;;

@Document(collection = "url_mappings")
public class UrlMapping {
    @Id
    private String id;
    @Indexed(unique = true)
    private String shortCode;
    private String longUrl;
    private String apiDevKey;
    private Instant createdAt;

    @Indexed(expireAfter = "0")
    private Instant expiresAt;

    private Boolean isDeleted;
    private Long clicks;

    public UrlMapping(String shortCode, String longUrl, String apiDevKey, Instant createdAt, Instant expiresAt, Boolean isDeleted, Long clicks) {
        this.shortCode = shortCode;
        this.longUrl = longUrl;
        this.apiDevKey = apiDevKey;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.isDeleted = isDeleted;
        this.clicks = clicks;
    }

    public UrlMapping() {
    }

    public UrlMapping(String shortCode, String longUrl, Instant expiresAt) {
        this.shortCode = shortCode;
        this.longUrl = longUrl;
        this.expiresAt = expiresAt;
    }

    public UrlMapping(String shortCode, String apiDevKey, boolean isDeleted) {
        this.shortCode = shortCode;
        this.apiDevKey = apiDevKey;
        this.isDeleted = isDeleted;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public String getApiDevKey() {
        return apiDevKey;
    }

    public void setApiDevKey(String apiDevKey) {
        this.apiDevKey = apiDevKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Boolean getDeleted() {
        return isDeleted;
    }

    public void setDeleted(Boolean deleted) {
        isDeleted = deleted;
    }

    public Long getClicks() {
        return clicks;
    }

    public void setClicks(Long clicks) {
        this.clicks = clicks;
    }
}

