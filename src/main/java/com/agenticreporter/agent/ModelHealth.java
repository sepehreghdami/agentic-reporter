package com.agenticreporter.agent;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Notices when the provider of the model is down. Then new questions are refused at once for a short time, instead of every
 * owner waiting for several timeouts.
 */
@Component
public class ModelHealth {

    public static final Duration PAUSE = Duration.ofSeconds(30);

    private final CircuitBreaker breaker = CircuitBreaker.of("model", CircuitBreakerConfig.custom()
            .slidingWindowSize(10).minimumNumberOfCalls(5).failureRateThreshold(50)
            .waitDurationInOpenState(PAUSE).automaticTransitionFromOpenToHalfOpenEnabled(true).permittedNumberOfCallsInHalfOpenState(2)
            .build());

    <T> T watch(Supplier<T> call) {
        return breaker.executeSupplier(call);
    }

    public boolean isDown() {
        return breaker.getState() == CircuitBreaker.State.OPEN;
    }

    /** For tests and for operators: forget what happened. */
    public void reset() {
        breaker.reset();
    }
}
