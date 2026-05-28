package com.Url_Shortener.Key_Generation_Service.controller;

import com.Url_Shortener.Key_Generation_Service.service.KeyGeneratorService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/kgs")
public class KgsHealthController {

    private final KeyGeneratorService kgsGeneratorService;

    @Value("${kgs.pool.warmup-min-size}")
    private int warmupMinSize;

    @Value("${kgs.pool.batch-size}")
    private int batchSize;

    public KgsHealthController(KeyGeneratorService kgsGeneratorService) {
        this.kgsGeneratorService = kgsGeneratorService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        long redisPoolSize  = kgsGeneratorService.getPoolSize();
        long mongoBackupSize = kgsGeneratorService.getMongoBackupSize();

        String status = redisPoolSize >= warmupMinSize ? "HEALTHY" : "LOW";

        Map<String, Object> result = new HashMap<>();
        result.put("status",          status);
        result.put("redisPoolSize",   redisPoolSize);
        result.put("mongoBackupSize", mongoBackupSize);
        result.put("minHealthySize",  warmupMinSize);
        result.put("defaultBatchSize", batchSize);

        return ResponseEntity.ok(result);
    }

    @PostMapping("/generate")
    public ResponseEntity<Map<String, Object>> generate(
            @RequestParam(defaultValue = "0") int count) {

        int actualCount = count > 0 ? count : batchSize;
        kgsGeneratorService.generateAndStore(actualCount);

        Map<String, Object> result = new HashMap<>();
        result.put("generated",     actualCount);
        result.put("redisPoolSize", kgsGeneratorService.getPoolSize());
        result.put("message",       "Key generation complete");

        return ResponseEntity.ok(result);
    }
}