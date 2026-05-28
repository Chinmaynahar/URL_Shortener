package com.app.url_shortener.configs;

import com.app.url_shortener.filters.RateLimitFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration
public class FilterConfig {

    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(
            RateLimitFilter rateLimitFilter) {

        FilterRegistrationBean<RateLimitFilter> registration =
                new FilterRegistrationBean<>(rateLimitFilter);

        registration.addUrlPatterns("/*");

        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);

        registration.setName("rateLimitFilter");
        return registration;
    }
}