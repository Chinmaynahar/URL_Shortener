package com.app.url_shortener.utils;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Set;

@Component
public class UrlValidator {

    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

   //blacklisted URLs didn't save it in DB for now
    private static final Set<String> BLOCKED_DOMAINS = Set.of(
            "malware-example.com",
            "phishing-example.net"
    );

    public boolean isValid(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }

        try {
            URI uri = new URI(url);

            String scheme = uri.getScheme();
            if (scheme == null || !ALLOWED_SCHEMES.contains(scheme.toLowerCase())) {
                return false;
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return false;
            }
            String lowerHost = host.toLowerCase();
            for (String blocked : BLOCKED_DOMAINS) {
                if (lowerHost.equals(blocked) || lowerHost.endsWith("." + blocked)) {
                    return false;
                }
            }
            return true;
        } catch (URISyntaxException e) {
            return false;
        }
    }
}