package com.Url_Shortener.Key_Generation_Service.repository;

import com.Url_Shortener.Key_Generation_Service.model.KgsKey;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface KgsRepository extends MongoRepository<KgsKey, String> {

    List<KgsKey> findByIsUsedFalseOrderByCreatedAtAsc(Pageable pageable);

    long countByIsUsedFalse();
}