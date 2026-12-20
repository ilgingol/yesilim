package com.yesilim.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class AppConfig {

    /** Testlerde "bugün"ü sabitlemek için saat ayrı bir bean olarak tanımlandı. */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
