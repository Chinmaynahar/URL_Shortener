package com.app.url_shortener.kafka;


import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;


@Slf4j
@Component
public class KgsRefillProducer {

    private static final String TOPIC = "kgs-refill";

    private final KafkaTemplate<String, String> kafkaTemplate;

    public KgsRefillProducer(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Async("asyncExecutor")
    public void publishRefillEvent(int requiredCount) {
        String payload = "{\"requiredCount\": " + requiredCount + "}";
        kafkaTemplate.send(TOPIC, "refill", payload)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish KGS refill event: {}", ex.getMessage());
                    } else {
                        log.info("KGS refill event published: requiredCount={}", requiredCount);
                    }
                });
    }
}