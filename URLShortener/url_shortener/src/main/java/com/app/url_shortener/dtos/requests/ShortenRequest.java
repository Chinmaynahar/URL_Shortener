package com.app.url_shortener.dtos.requests;

import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.URL;


public class ShortenRequest {


    @NotBlank(message = "longUrl must not be blank")
    @URL(message = "longUrl must be a valid URL")
    @Size(max = 2048, message = "Url must not exceed 2048 characters")
    private String longUrl;

    @Pattern(
            regexp = "^$|^[a-zA-Z0-9-]{4,20}$",
            message = "customAlias may only contain letters, numbers, and hyphens and must be 4–20 characters or empty"
    )
    private String customAlias;

    @Min(value = 1, message = "expiresInMinutes must be at least 1")
    @Max(value = 525960, message = "expiresInMinutes cannot exceed 1 year")
    private Long expiresInMinutes;

    @NotBlank(message = "apiDevKey must not be blank")
    private String apiDevKey;

    public ShortenRequest(String longUrl, String customAlias, Long expiresInMinutes, String apiDevKey) {
        this.longUrl = longUrl;
        this.customAlias = customAlias;
        this.expiresInMinutes = expiresInMinutes;
        this.apiDevKey = apiDevKey;
    }

    public String getLongUrl() {
        return longUrl;
    }

    public void setLongUrl(String longUrl) {
        this.longUrl = longUrl;
    }

    public String getCustomAlias() {
        return customAlias;
    }

    public void setCustomAlias(String customAlias) {
        this.customAlias = customAlias;
    }

    public Long getExpiresInMinutes() {
        return expiresInMinutes;
    }

    public void setExpiresInMinutes(Long expiresInMinutes) {
        this.expiresInMinutes = expiresInMinutes;
    }

    public String getApiDevKey() {
        return apiDevKey;
    }

    public void setApiDevKey(String apiDevKey) {
        this.apiDevKey = apiDevKey;
    }
}