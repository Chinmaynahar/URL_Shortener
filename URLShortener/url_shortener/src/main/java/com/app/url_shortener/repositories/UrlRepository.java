package com.app.url_shortener.repositories;

import com.app.url_shortener.models.UrlMapping;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UrlRepository extends MongoRepository<UrlMapping, String> {

    Optional< UrlMapping> findByShortCodeAndIsDeletedFalse(String shortCode);
    Optional<UrlMapping> findByShortCodeAndApiDevKey(String shortCode, String apiDevKey);
     Boolean existsByShortCode(String shortCode);
}
