package com.Url_Shortener.Key_Generation_Service;

import com.Url_Shortener.Key_Generation_Service.model.KgsKey;
import com.Url_Shortener.Key_Generation_Service.repository.KgsRepository;
import com.Url_Shortener.Key_Generation_Service.service.KeyGeneratorService;
import com.Url_Shortener.Key_Generation_Service.util.Base62Encoder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KeyGeneratorServiceTest {

    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private KgsRepository                 kgsRepository;
    @Mock private ListOperations<String, String> listOps;
    @Mock private ValueOperations<String, String> valueOps;

    private KeyGeneratorService service;
    private final Base62Encoder encoder = new Base62Encoder();

    @BeforeEach
    void setup() {
        service = new KeyGeneratorService(redisTemplate, kgsRepository, encoder);


        ReflectionTestUtils.setField(service, "poolRedisKey",      "kgs:pool");
        ReflectionTestUtils.setField(service, "batchSize",         100);
        ReflectionTestUtils.setField(service, "warmupMinSize",     200);
        ReflectionTestUtils.setField(service, "counterRedisKey",   "kgs:counter");
        ReflectionTestUtils.setField(service, "startCounter",      1_000_000_000L);
        ReflectionTestUtils.setField(service, "keyLength",         6);
    }


    @Test
    @DisplayName("generateAndStore() pushes exactly count keys into Redis")
    void generateAndStore_pushesCorrectCountToRedis() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(valueOps.increment("kgs:counter"))
                .thenReturn(1_000_000_001L, 1_000_000_002L, 1_000_000_003L,
                        1_000_000_004L, 1_000_000_005L);
        when(listOps.rightPushAll(eq("kgs:pool"), anyList())).thenReturn(5L);
        when(listOps.size("kgs:pool")).thenReturn(5L);
        service.generateAndStore(5);

        ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
        verify(listOps).rightPushAll(eq("kgs:pool"), keysCaptor.capture());
        assertThat(keysCaptor.getValue()).hasSize(5);
    }

    @Test
    @DisplayName("generateAndStore() saves same keys to MongoDB as backup")
    void generateAndStore_savesAllKeysToMongo() {
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment("kgs:counter"))
                .thenReturn(1_000_000_001L, 1_000_000_002L, 1_000_000_003L);
        when(listOps.rightPushAll(anyString(), anyList())).thenReturn(3L);
        when(listOps.size(anyString())).thenReturn(3L);

        service.generateAndStore(3);

        // MongoDB saveAll should receive 3 KgsKey documents
        ArgumentCaptor<List<KgsKey>> mongoCaptor = ArgumentCaptor.forClass(List.class);
        verify(kgsRepository).saveAll(mongoCaptor.capture());
        assertThat(mongoCaptor.getValue()).hasSize(3);
        assertThat(mongoCaptor.getValue()).allMatch(k -> !k.isUsed());
    }

    @Test
    @DisplayName("generateAndStore() produces all unique keys")
    void generateAndStore_producesUniqueKeys() {
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        // Return sequential counter values → unique Base62 codes
        Long[] counters = new Long[10];
        for (int i = 0; i < 10; i++) {
            counters[i] = 1_000_000_001L + i;
        }
        when(valueOps.increment("kgs:counter")).thenReturn(counters[0], java.util.Arrays.copyOfRange(counters, 1, counters.length));
        when(listOps.rightPushAll(anyString(), anyList())).thenReturn(10L);
        when(listOps.size(anyString())).thenReturn(10L);

        service.generateAndStore(10);

        ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
        verify(listOps).rightPushAll(anyString(), keysCaptor.capture());

        List<String> keys = keysCaptor.getValue();
        long distinctCount = keys.stream().distinct().count();
        assertThat(distinctCount).isEqualTo(keys.size());
    }

    @Test
    @DisplayName("generateAndStore() generated keys match Base62 pattern")
    void generateAndStore_keysAreBase62() {
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment("kgs:counter")).thenReturn(1_000_000_001L);
        when(listOps.rightPushAll(anyString(), anyList())).thenReturn(1L);
        when(listOps.size(anyString())).thenReturn(1L);

        service.generateAndStore(1);

        ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
        verify(listOps).rightPushAll(anyString(), keysCaptor.capture());

        keysCaptor.getValue().forEach(key ->
                assertThat(key).matches("[0-9A-Za-z]+")
        );
    }

    @Test
    @DisplayName("getPoolSize() returns Redis list size")
    void getPoolSize_returnsRedisSize() {
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(listOps.size("kgs:pool")).thenReturn(4500L);
        assertThat(service.getPoolSize()).isEqualTo(4500L);
    }

    @Test
    @DisplayName("getPoolSize() returns 0 when Redis key does not exist")
    void getPoolSize_nullFromRedis_returnsZero() {
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(listOps.size("kgs:pool")).thenReturn(null);
        assertThat(service.getPoolSize()).isZero();
    }

    @Test
    @DisplayName("getMongoBackupSize() delegates to repository")
    void getMongoBackupSize_delegatesToRepository() {
        when(kgsRepository.countByIsUsedFalse()).thenReturn(3200L);
        assertThat(service.getMongoBackupSize()).isEqualTo(3200L);
    }
}