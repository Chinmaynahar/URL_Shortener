package com.Url_Shortener.Key_Generation_Service.service;

import com.Url_Shortener.Key_Generation_Service.model.KgsKey;
import com.Url_Shortener.Key_Generation_Service.repository.KgsRepository;
import com.Url_Shortener.Key_Generation_Service.util.Base62Encoder;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class KeyGeneratorService {

    private final RedisTemplate<String, String> redisTemplate;
    private final KgsRepository                 kgsRepository;
    private final Base62Encoder                 base62Encoder;

    @Value("${kgs.pool.redis-key}")
    private String poolRedisKey;

    @Value("${kgs.pool.batch-size}")
    private int batchSize;

    @Value("${kgs.pool.warmup-min-size}")
    private int warmupMinSize;

    @Value("${kgs.key.counter-redis-key}")
    private String counterRedisKey;

    @Value("${kgs.key.start-counter}")
    private long startCounter;

    @Value("${kgs.key.length}")
    private int keyLength;


    @PostConstruct
    public void warmUp() {
        log.info("KGS warm-up starting...");

        redisTemplate.opsForValue().setIfAbsent(counterRedisKey, String.valueOf(startCounter));

        Long poolSize = redisTemplate.opsForList().size(poolRedisKey);
        long size = poolSize != null ? poolSize : 0;

        log.info("KGS pool size on startup: {}", size);

        if (size >= warmupMinSize) {
            log.info("KGS pool healthy on startup (size={}), skipping warm-up", size);
            return;
        }

        long mongoBackup = kgsRepository.countByIsUsedFalse();
        if (mongoBackup > 0) {
            log.info("Reloading {} unused keys from MongoDB backup into Redis", mongoBackup);
            reloadFromMongo();
        } else {
            log.info("No backup keys found in MongoDB. Generating initial batch of {}", batchSize);
            generateAndStore(batchSize);
        }

        log.info("KGS warm-up complete. Pool size: {}",
                redisTemplate.opsForList().size(poolRedisKey));
    }
    @Transactional
    public void generateAndStore(int count) {
        log.info("Generating {} keys...", count);

        List<String> generatedKeys = new ArrayList<>(count);
        List<KgsKey> mongoDocuments = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            String key = generateNextKey();
            generatedKeys.add(key);
            mongoDocuments.add(new KgsKey(key,false,Instant.now()));
        }
        redisTemplate.opsForList().rightPushAll(poolRedisKey, generatedKeys);

        kgsRepository.saveAll(mongoDocuments);

        log.info("Generated and stored {} keys. Pool size now: {}",
                count, redisTemplate.opsForList().size(poolRedisKey));
    }

       public long getPoolSize() {
        Long size = redisTemplate.opsForList().size(poolRedisKey);
        return size != null ? size : 0;
    }

    public long getMongoBackupSize() {
        return kgsRepository.countByIsUsedFalse();
    }


    private String generateNextKey() {
        Long counter = redisTemplate.opsForValue().increment(counterRedisKey);
        if (counter == null) {
            throw new IllegalStateException("Redis counter returned null – Redis may be unavailable");
        }
        String key = base62Encoder.encode(counter);

        if (key.length() > keyLength) {
            key = key.substring(key.length() - keyLength);
        }
        return key;
    }
    @Transactional
    private void reloadFromMongo() {
        List<KgsKey> backupKeys = kgsRepository
                .findByIsUsedFalseOrderByCreatedAtAsc(PageRequest.of(0, 2000));

        if (backupKeys.isEmpty()) {
            return;
        }

        List<String> keys = backupKeys.stream().map(KgsKey::getKey).toList();
        redisTemplate.opsForList().rightPushAll(poolRedisKey, keys);

        backupKeys.forEach(k -> k.setUsed(true));
        kgsRepository.saveAll(backupKeys);

        log.info("Reloaded {} keys from MongoDB into Redis", keys.size());
    }
}