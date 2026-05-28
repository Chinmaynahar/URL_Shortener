package com.app.url_shortener.configs;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestTemplate;

import java.util.concurrent.Executor;


@Configuration
public class AppConfig {

    @Bean(name = "asyncExecutor")
    public Executor asyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);//minimum alive threads
        executor.setMaxPoolSize(20);//max threads
        executor.setQueueCapacity(100);//message capacity
        executor.setThreadNamePrefix("async-");//async-1,async-2
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}