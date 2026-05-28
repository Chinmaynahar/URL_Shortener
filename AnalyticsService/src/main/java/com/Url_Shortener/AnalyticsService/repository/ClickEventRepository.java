package com.Url_Shortener.AnalyticsService.repository;

import com.Url_Shortener.AnalyticsService.model.ClickEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface ClickEventRepository extends MongoRepository<ClickEvent, String> {
     long countByShortCode(String shortCode);
     List<ClickEvent> findByShortCodeOrderByTimestampDesc(String shortCode, Pageable pageable);
     //use for getting clicks stats in last 24 hrs or 1hour etc
     long countByShortCodeAndTimestampAfter(String shortCode, Instant since);
    void deleteByTimestampBefore(Instant cutoff);

}
