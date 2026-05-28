package com.Url_Shortener.AnalyticsService.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "url_mappings")
public class UrlMapping {

    @Id
    private String id;

    @Indexed(unique = true)
    private String shortCode;

    private String longUrl;

    private Instant createdAt;

    private Instant expiresAt;

    private long clicks;

    private boolean isDeleted;
}
