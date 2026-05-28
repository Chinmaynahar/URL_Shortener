package com.Url_Shortener.Key_Generation_Service.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "kgs_keys")
public class KgsKey {

    @Id
    private String id;

    @Indexed(unique = true)
    private String key;

    @Indexed
    private boolean isUsed = false;

    private Instant createdAt;

    public KgsKey(String id, String key, boolean isUsed, Instant createdAt) {
        this.id = id;
        this.key = key;
        this.isUsed = isUsed;
        this.createdAt = createdAt;
    }

    public KgsKey() {
    }

    public KgsKey(String key, boolean isUsed, Instant createdAt) {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public boolean isUsed() {
        return isUsed;
    }

    public void setUsed(boolean used) {
        isUsed = used;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}