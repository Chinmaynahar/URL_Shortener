package com.Url_Shortener.AnalyticsService;

import com.Url_Shortener.AnalyticsService.dto.response.AnalyticsResponseDto;
import com.Url_Shortener.AnalyticsService.exceptions.ShortCodeNotFoundException;
import com.Url_Shortener.AnalyticsService.model.ClickEvent;
import com.Url_Shortener.AnalyticsService.model.UrlMapping;
import com.Url_Shortener.AnalyticsService.repository.ClickEventRepository;
import com.Url_Shortener.AnalyticsService.repository.UrlMappingRepository;
import com.Url_Shortener.AnalyticsService.service.AnalyticsService;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock private ClickEventRepository clickEventRepository;
    @Mock private UrlMappingRepository urlMappingRepository;
    @Mock private MongoTemplate mongoTemplate;

    @InjectMocks
    private AnalyticsService analyticsService;

    private final String TEST_CODE = "abc123";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(analyticsService, "recentClicksLimit", 5);
    }

    @Mock
    private BulkOperations bulkOperations;

    @Test
    @DisplayName("recordClickEventsBatch should bulk insert events and execute bulk updates for counters")
    void recordClickEventsBatch_Success() {
        String TEST_CODE = "15fw9Q";
        List<ClickEvent> clickEvents = new ArrayList<>();

        ClickEvent event1 = new ClickEvent();
        event1.setShortCode(TEST_CODE);
        event1.setIpAddress("192.168.1.1");

        ClickEvent event2 = new ClickEvent();
        event2.setShortCode(TEST_CODE);
        event2.setIpAddress("192.168.1.2");

        clickEvents.add(event1);
        clickEvents.add(event2);

        when(mongoTemplate.bulkOps(eq(BulkOperations.BulkMode.UNORDERED), eq(UrlMapping.class)))
                .thenReturn(bulkOperations);
        analyticsService.recordClickEventsBatch(clickEvents);
        verify(mongoTemplate, times(1)).insertAll(clickEvents);
        verify(mongoTemplate, times(1)).bulkOps(BulkOperations.BulkMode.UNORDERED, UrlMapping.class);
        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);


        verify(bulkOperations, times(1)).updateOne(queryCaptor.capture(), updateCaptor.capture());
        verify(bulkOperations, times(1)).execute();


        Query capturedQuery = queryCaptor.getValue();
        Update capturedUpdate = updateCaptor.getValue();


        assertThat(capturedQuery.getQueryObject().get("shortCode")).isEqualTo(TEST_CODE);

        Object incBlock = capturedUpdate.getUpdateObject().get("$inc");
        assertThat(incBlock).isNotNull();

        if (incBlock instanceof Document) {
            assertThat(((Document) incBlock).get("clicks")).isEqualTo(2L);
        } else if (incBlock instanceof Map) {
            assertThat(((Map<?, ?>) incBlock).get("clicks")).isEqualTo(2L);
        }
    }

    @Test
    @DisplayName("getStats should return full DTO when shortCode exists")
    void getStats_Success() {
        when(urlMappingRepository.findByShortCodeAndIsDeletedFalse(TEST_CODE))
                .thenReturn(Optional.of(new UrlMapping()));

        when(clickEventRepository.countByShortCode(TEST_CODE)).thenReturn(100L);
        when(clickEventRepository.countByShortCodeAndTimestampAfter(eq(TEST_CODE), any(Instant.class)))
                .thenReturn(10L);
        when(clickEventRepository.findByShortCodeOrderByTimestampDesc(eq(TEST_CODE), any(PageRequest.class)))
                .thenReturn(List.of(new ClickEvent()));

        AnalyticsResponseDto result = analyticsService.getStats(TEST_CODE);

        assertThat(result.getShortCode()).isEqualTo(TEST_CODE);
        assertThat(result.getTotalClicks()).isEqualTo(100L);
        assertThat(result.getClicksLastNHours()).isEqualTo(10L);
        assertThat(result.getRecentEvents()).hasSize(1);
    }

    @Test
    @DisplayName("getStats should throw exception when shortCode is missing/deleted")
    void getStats_NotFound_ThrowsException() {
        when(urlMappingRepository.findByShortCodeAndIsDeletedFalse(TEST_CODE))
                .thenReturn(Optional.empty());

        assertThrows(ShortCodeNotFoundException.class, () -> analyticsService.getStats(TEST_CODE));

        verify(clickEventRepository, never()).countByShortCode(anyString());
    }

    @Test
    @DisplayName("getClicksInNHours should calculate correct count for custom hour window")
    void getClicksInNHours_Success() {
        when(urlMappingRepository.findByShortCodeAndIsDeletedFalse(TEST_CODE))
                .thenReturn(Optional.of(new UrlMapping()));
        when(clickEventRepository.countByShortCodeAndTimestampAfter(eq(TEST_CODE), any(Instant.class)))
                .thenReturn(5L);

        AnalyticsResponseDto result = analyticsService.getClicksInNHours(TEST_CODE, 5);

        assertThat(result.getClicksLastNHours()).isEqualTo(5L);
        verify(clickEventRepository).countByShortCodeAndTimestampAfter(eq(TEST_CODE), any(Instant.class));
    }

    @Test
    @DisplayName("getClickCount should return total count from repository")
    void getClickCount_Success() {
        when(clickEventRepository.countByShortCode(TEST_CODE)).thenReturn(50L);

        long count = analyticsService.getClickCount(TEST_CODE);

        assertThat(count).isEqualTo(50L);
    }
}