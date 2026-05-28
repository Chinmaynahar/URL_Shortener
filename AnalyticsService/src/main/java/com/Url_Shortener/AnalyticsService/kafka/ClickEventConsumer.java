package com.Url_Shortener.AnalyticsService.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.Url_Shortener.AnalyticsService.model.ClickEvent;
import com.Url_Shortener.AnalyticsService.service.AnalyticsService;

import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Kafka consumer that listens on the "click-events" topic.
 *
 * One message is published per redirect by the main service.
 * Each message is a JSON-serialised ClickEvent.
 *
 * Ack mode is BATCH (configured in KafkaConsumerConfig):
 *   Offsets are committed after the entire poll batch is processed.
 *   If the service crashes mid-batch, events will be re-delivered and
 *   click counts may increment twice for those events.
 *   This is acceptable for analytics – at-least-once delivery is fine.
 *
 * Concurrency = 3 (configured in KafkaConsumerConfig):
 *   Three consumer threads each handling 2 of the 6 partitions on click-events.
 *   Increase concurrency (up to partition count) if consumer lag grows.
 *
 * Deserialization failures:
 *   A malformed message is logged and skipped – we never want a single
 *   bad message to stall the entire partition.
 */
@Slf4j
@Component
public class ClickEventConsumer {

    private final AnalyticsService analyticsService;
    private final ObjectMapper     objectMapper;

    public ClickEventConsumer(AnalyticsService analyticsService, ObjectMapper objectMapper) {
        this.analyticsService = analyticsService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics           = "click-events",
            groupId          = "analytics-service",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onClickEvent(@Payload List<String> messages) {
        log.info("Polled a batch of {} events from Kafka", messages.size());
        List<ClickEvent> validEvents = new ArrayList<>();
        for (String message : messages) {
            try {
                ClickEvent event = objectMapper.readValue(message, ClickEvent.class);
                validEvents.add(event);
            } catch (Exception e) {
                log.error("Failed to deserialize click event payload. Skipping. Error: {}", e.getMessage());
            }
        }

        if (!validEvents.isEmpty()) {
            try {
                // Offload the clean collection to the bulk processing engine
                analyticsService.recordClickEventsBatch(validEvents);
            } catch (Exception e) {
                log.error("Fatal error processing batch database writes", e);
            }
        }
    }
}