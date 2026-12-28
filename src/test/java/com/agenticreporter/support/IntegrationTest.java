package com.agenticreporter.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistrar;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The whole application with the settings for development, on the database of {@link TestDatabase}. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = {
        "spring.main.banner-mode=off",
        "spring.ai.model.chat=none",                       // no real model: ScriptedModel plays its part
        "reporter.limits.questions-per-minute=1000",       // RequestRatesTest checks this limit
        "reporter.limits.report-calls-per-minute=1000",
        "reporter.sample-data.from=2026-10-01"})          // a shorter time than in development, but with all planted events
@ActiveProfiles("dev")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Import(IntegrationTest.DatabaseSettings.class)
public @interface IntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    class DatabaseSettings {

        @Bean
        ScriptedModel scriptedModel() {
            return new ScriptedModel();
        }

        @Bean
        DynamicPropertyRegistrar databaseUrl() {
            return registry -> {
                registry.add("spring.datasource.url", TestDatabase::url);
                registry.add("REPORTER_DB_PASSWORD", TestDatabase::password);
            };
        }
    }
}
