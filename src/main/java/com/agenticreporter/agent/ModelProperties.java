package com.agenticreporter.agent;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;

/**
 * Settings of the model that Spring AI has no property for.
 *
 * @param effort             how much the model thinks: low, medium, high, xhigh or max
 * @param inputIncludesCache whether the provider counts cached tokens as input tokens too
 * @param price              dollars per million tokens. They must be changed together with the model
 */
@ConfigurationProperties("reporter.model")
public record ModelProperties(@DefaultValue("medium") String effort, @DefaultValue("false") boolean inputIncludesCache, @DefaultValue Price price) {

    public record Price(@DefaultValue("2") BigDecimal input, @DefaultValue("0.10") BigDecimal cacheRead, @DefaultValue("2.50") BigDecimal cacheWrite,
                        @DefaultValue("10") BigDecimal output) {
    }

    public BigDecimal cost(Budget used) {
        long newInput = inputIncludesCache ? used.inputTokens() - used.cacheReadTokens() - used.cacheWriteTokens() : used.inputTokens();
        return price.input().multiply(BigDecimal.valueOf(newInput))
                .add(price.cacheRead().multiply(BigDecimal.valueOf(used.cacheReadTokens())))
                .add(price.cacheWrite().multiply(BigDecimal.valueOf(used.cacheWriteTokens())))
                .add(price.output().multiply(BigDecimal.valueOf(used.outputTokens())))
                .movePointLeft(6);
    }
}
