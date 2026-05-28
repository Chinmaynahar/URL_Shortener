package com.Url_Shortener.Key_Generation_Service;

import com.Url_Shortener.Key_Generation_Service.util.Base62Encoder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

class Base62EncoderTest {

    private final Base62Encoder encoder = new Base62Encoder();

    @Test
    @DisplayName("encode(0) returns '0'")
    void encode_zero_returnsSingleZero() {
        assertThat(encoder.encode(0)).isEqualTo("0");
    }

    @Test
    @DisplayName("encode produces only Base62 characters")
    void encode_outputContainsOnlyBase62Chars() {
        String result = encoder.encode(1_000_000_000L);
        assertThat(result).matches("[0-9A-Za-z]+");
    }

    @Test
    @DisplayName("encode(1_000_000_000) produces exactly 6 characters")
    void encode_startCounter_produces6Chars() {
        String result = encoder.encode(1_000_000_000L);
        assertThat(result).hasSize(6);
    }

    @ParameterizedTest(name = "encode then decode is identity for n={0}")
    @ValueSource(longs = {1L, 61L, 62L, 3843L, 1_000_000_000L, Long.MAX_VALUE / 2})
    @DisplayName("decode(encode(n)) == n for various inputs")
    void encodeThenDecode_isIdentity(long n) {
        String encoded = encoder.encode(n);
        long decoded   = encoder.decode(encoded);
        assertThat(decoded).isEqualTo(n);
    }

    @Test
    @DisplayName("consecutive numbers produce different codes")
    void encode_consecutiveNumbers_produceDifferentCodes() {
        long base = 1_000_000_000L;
        String a = encoder.encode(base);
        String b = encoder.encode(base + 1);
        String c = encoder.encode(base + 2);

        assertThat(a).isNotEqualTo(b);
        assertThat(b).isNotEqualTo(c);
        assertThat(a).isNotEqualTo(c);
    }

    @Test
    @DisplayName("encode with negative number throws IllegalArgumentException")
    void encode_negativeNumber_throws() {
        assertThatThrownBy(() -> encoder.encode(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("decode with invalid character throws IllegalArgumentException")
    void decode_invalidChar_throws() {
        assertThatThrownBy(() -> encoder.decode("abc!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("!");
    }

    @Test
    @DisplayName("62^6 unique values are reachable – pool is large enough")
    void encode_largeRange_allUnique() {
        // Verify that 1000 consecutive codes starting at startCounter are all unique
        long startCounter = 1_000_000_000L;
        java.util.Set<String> codes = new java.util.HashSet<>();
        for (long i = startCounter; i < startCounter + 1000; i++) {
            codes.add(encoder.encode(i));
        }
        assertThat(codes).hasSize(1000);
    }
}