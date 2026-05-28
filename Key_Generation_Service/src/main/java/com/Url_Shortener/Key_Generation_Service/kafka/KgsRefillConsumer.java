package com.Url_Shortener.Key_Generation_Service.kafka;

import com.Url_Shortener.Key_Generation_Service.service.KeyGeneratorService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;


import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Listens on the "kgs-refill" topic and triggers key generation.
 * The main service publishes this event when:
 *   a) Pool drops below the refill-trigger-size threshold
 *   b) Pool is completely empty (urgent refill with larger count)
 * Ack mode is MANUAL_IMMEDIATE (configured in KafkaConsumerConfig):
 *   - We only ack after generateAndStore() completes successfully.
 *   - If the service crashes mid-generation, the event will be re-delivered
 *     on restart and the keys will be generated again (idempotent –
 *     duplicate keys in the pool are harmless; they get used in FIFO order).
 */
@Slf4j
@Component
public class KgsRefillConsumer {

    private final KeyGeneratorService kgsGeneratorService;
    private final ObjectMapper        objectMapper;

    public KgsRefillConsumer(KeyGeneratorService kgsGeneratorService, ObjectMapper objectMapper) {
        this.kgsGeneratorService = kgsGeneratorService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics   = "kgs-refill",
            groupId  = "kgs-service",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onRefillEvent(@Payload String message, Acknowledgment ack) {
        log.info("Received kgs-refill event: {}", message);

        try {
            int requiredCount = parseRequiredCount(message);

            if (requiredCount <= 0) {
                log.warn("Ignoring kgs-refill event with invalid count: {}", requiredCount);
                ack.acknowledge();
                return;
            }

            int safeCount = Math.min(requiredCount, 10_000);
            if (safeCount != requiredCount) {
                log.warn("Capping requiredCount from {} to {}", requiredCount, safeCount);
            }

            kgsGeneratorService.generateAndStore(safeCount);

            ack.acknowledge();
            log.info("kgs-refill complete. Count={}, pool size={}",
                    safeCount, kgsGeneratorService.getPoolSize());

        } catch (Exception e) {
            log.error("Failed to process kgs-refill event: {}. Message will be retried.", e.getMessage(), e);
        }
    }

    private int parseRequiredCount(String message) {
        try {
            JsonNode node = objectMapper.readTree(message);
            JsonNode countNode = node.get("requiredCount");
            return countNode != null ? countNode.asInt(1000) : 1000;
        } catch (Exception e) {
            log.warn("Could not parse kgs-refill payload '{}', using default count 1000", message);
            return 1000;
        }
    }
}