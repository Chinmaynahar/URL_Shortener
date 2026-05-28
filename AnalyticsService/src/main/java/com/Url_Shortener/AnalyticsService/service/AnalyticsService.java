package com.Url_Shortener.AnalyticsService.service;

import com.Url_Shortener.AnalyticsService.dto.response.AnalyticsResponseDto;
import com.Url_Shortener.AnalyticsService.exceptions.ShortCodeNotFoundException;
import com.Url_Shortener.AnalyticsService.model.ClickEvent;
import com.Url_Shortener.AnalyticsService.model.UrlMapping;
import com.Url_Shortener.AnalyticsService.repository.ClickEventRepository;
import com.Url_Shortener.AnalyticsService.repository.UrlMappingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.springframework.data.mongodb.core.query.Criteria.where;

@Slf4j
@Service
public class AnalyticsService {

    private final ClickEventRepository clickEventRepository;
    private final UrlMappingRepository urlMappingRepository;
    private final MongoTemplate mongoTemplate;

    public AnalyticsService(ClickEventRepository clickEventRepository, UrlMappingRepository urlMappingRepository, MongoTemplate mongoTemplate) {
        this.clickEventRepository = clickEventRepository;
        this.urlMappingRepository = urlMappingRepository;
        this.mongoTemplate = mongoTemplate;
    }
    @Value("${analytics.recent-clicks-limit}")
    private int recentClicksLimit;

    public void recordClickEventsBatch(List<ClickEvent> clickEvents) {
        long startTime = System.currentTimeMillis();

        mongoTemplate.insertAll(clickEvents);
        Map<String, Long> codeAggregationMap = clickEvents.stream()
                .collect(Collectors.groupingBy(ClickEvent::getShortCode, Collectors.counting()));
        BulkOperations bulkOps = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, UrlMapping.class);

        codeAggregationMap.forEach((shortCode, totalInBatch) -> {
            Query query = new Query(where("shortCode").is(shortCode));
            Update update = new Update().inc("clicks", totalInBatch);
            bulkOps.updateOne(query, update);
        });

        bulkOps.execute();

        log.info("Batch of {} clicks saved and merged in {}ms", clickEvents.size(), (System.currentTimeMillis() - startTime));
    }

    public AnalyticsResponseDto getStats(String shortCode) {
        urlMappingRepository
                .findByShortCodeAndIsDeletedFalse(shortCode)
                .orElseThrow(() -> new ShortCodeNotFoundException(shortCode));

        long totalClicks   = clickEventRepository.countByShortCode(shortCode);
        long clicksLast24h = clickEventRepository.countByShortCodeAndTimestampAfter(
                shortCode, Instant.now().minus(24, ChronoUnit.HOURS));

        List<ClickEvent> recent = clickEventRepository
                .findByShortCodeOrderByTimestampDesc(
                        shortCode, PageRequest.of(0, recentClicksLimit));

        return new  AnalyticsResponseDto(shortCode,totalClicks,clicksLast24h,recent);
    }

    public AnalyticsResponseDto getClicksInNHours(String shortCode,int hours) {
        urlMappingRepository
                .findByShortCodeAndIsDeletedFalse(shortCode)
                .orElseThrow(() -> new ShortCodeNotFoundException(shortCode));
        long totalClicks   = clickEventRepository.countByShortCode(shortCode);
        long clicksLastNHours=clickEventRepository.countByShortCodeAndTimestampAfter(shortCode,Instant.now().minus(hours, ChronoUnit.HOURS));
        return new AnalyticsResponseDto(shortCode,clicksLastNHours);
    }

    public long getClickCount(String shortCode) {
        return clickEventRepository.countByShortCode(shortCode);
    }
}
