package com.Url_Shortener.Key_Generation_Service.util;

import org.springframework.stereotype.Component;
@Component
public class Base62Encoder {

    private static final String ALPHABET =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final int BASE = 62;

    public String encode(long number) {
        if (number < 0) {
            throw new IllegalArgumentException("Number must be non-negative, got: " + number);
        }
        if (number == 0) {
            return String.valueOf(ALPHABET.charAt(0));
        }

        StringBuilder sb = new StringBuilder();
        while (number > 0) {
            sb.append(ALPHABET.charAt((int) (number % BASE)));
            number /= BASE;
        }
        return sb.reverse().toString();
    }
    public long decode(String encoded) {
        long result = 0;
        for (char c : encoded.toCharArray()) {
            int index = ALPHABET.indexOf(c);
            if (index == -1) {
                throw new IllegalArgumentException(
                        "Invalid Base62 character '" + c + "' in string: " + encoded);
            }
            result = result * BASE + index;
        }
        return result;
    }
}