package com.agenticreporter.limits;

import com.agenticreporter.identity.AccessScope;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** How often one user may ask. Every copy of the application counts for itself: this only stops floods, the daily limits are exact. */
@Component
public class RequestRates {

    private final Rate questions;
    private final Rate reports;

    RequestRates(LimitProperties limits) {
        this.questions = new Rate(limits.questionsPerMinute());
        this.reports = new Rate(limits.reportCallsPerMinute());
    }

    public void countQuestion(AccessScope scope) {
        questions.count(scope);
    }

    void countReport(AccessScope scope) {
        reports.count(scope);
    }

    @Scheduled(fixedDelayString = "PT10M")
    void forgetIdleUsers() {
        questions.forgetIdleUsers();
        reports.forgetIdleUsers();
    }

    private record Rate(int perMinute, Map<Long, Bucket> buckets) {

        Rate(int perMinute) {
            this(perMinute, new ConcurrentHashMap<>());
        }

        void count(AccessScope scope) {
            Bucket bucket = buckets.computeIfAbsent(scope.userId(), user -> Bucket.builder()
                    .addLimit(limit -> limit.capacity(perMinute).refillGreedy(perMinute, Duration.ofMinutes(1))).build());
            ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
            if (!probe.isConsumed()) {
                throw new RequestRefused(Refusal.TOO_FAST, scope.business(), Duration.ofNanos(probe.getNanosToWaitForRefill()).plusSeconds(1));
            }
        }

        /** A full bucket knows nothing that a new one would not know. */
        void forgetIdleUsers() {
            buckets.values().removeIf(bucket -> bucket.getAvailableTokens() >= perMinute);
        }
    }
}
