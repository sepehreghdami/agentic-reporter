package com.agenticreporter.calendar;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneOffset;

/** The one clock of the application. Nothing else asks the computer what day it is. */
@Configuration(proxyBeanMethods = false)
class ClockConfiguration {

    @Bean
    Clock clock(ClockProperties properties) {
        return properties.fixedAt() == null
                ? Clock.systemUTC()
                : Clock.fixed(properties.fixedAt().toInstant(), ZoneOffset.UTC);
    }
}
