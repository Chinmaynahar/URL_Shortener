package com.Url_Shortener.AnalyticsService.repository;

import com.Url_Shortener.AnalyticsService.model.UrlMapping;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UrlMappingRepository extends MongoRepository<UrlMapping, String> {
    // Used by AnalyticsService.getStats() to return 404 for unknown codes rather than returning zero-count stats that look like valid data.
    Optional<UrlMapping> findByShortCodeAndIsDeletedFalse(String shortCode);
}
