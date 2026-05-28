package com.app.url_shortener.utils;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.regex.Pattern;

@Component
public class AliasValidator {


    private static final Pattern ALIAS_PATTERN = Pattern.compile("^[a-zA-Z0-9-]+$");
    @Value("${app.url.minCustomAliasLength}")
    private int min;
    @Value("${app.url.maxCustomAliasLength}")
    private int max;
    private static final Set<String> RESERVED_WORDS = Set.of(
            "api", "admin", "health", "metrics", "actuator",
            "shorten", "redirect", "analytics", "login", "logout",
            "signup", "dashboard", "docs", "swagger", "favicon"
    );

    public boolean isValid(String alias) {
        if (alias == null || alias.isBlank()) {
            return false;
        }
        if (alias.length() < min || alias.length() > max) {
            return false;
        }
        if (!ALIAS_PATTERN.matcher(alias).matches()) {
            return false;
        }
        return !RESERVED_WORDS.contains(alias.toLowerCase());
    }
}