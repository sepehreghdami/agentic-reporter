package com.agenticreporter.agent;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.metadata.DefaultUsage;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ModelPropertiesTest {

    private static final ModelProperties.Price PRICE = new ModelProperties.Price(new BigDecimal("2"), new BigDecimal("0.10"), new BigDecimal("2.50"), new BigDecimal("10"));

    @Test
    void addsCachedTokensThatAreCountedSeparately() {
        assertThat(new ModelProperties("medium", false, PRICE).cost(used(1_000_000, 500_000L))).isEqualByComparingTo("3.05");       // 2 + 0.05 + 1
    }

    @Test
    void doesNotPayTwiceForCachedTokensThatAreAlsoInput() {
        assertThat(new ModelProperties("medium", true, PRICE).cost(used(1_000_000, 500_000L))).isEqualByComparingTo("2.05");        // 1 + 0.05 + 1
    }

    private static Budget used(int input, Long cacheRead) {
        Budget budget = new Budget(new BudgetProperties(Duration.ofMinutes(3), 20, 40, 16_000, Duration.ofSeconds(30)));
        budget.add(new DefaultUsage(input, 100_000, input + 100_000, null, cacheRead, null));
        return budget;
    }
}
