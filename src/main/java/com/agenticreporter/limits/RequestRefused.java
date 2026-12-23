package com.agenticreporter.limits;

import com.agenticreporter.identity.BusinessProfile;

import java.time.Duration;
import java.time.Instant;

/** The request is refused, and the caller may try again later. */
public class RequestRefused extends RuntimeException {

    private final Refusal refusal;
    private final BusinessProfile business;
    private final Instant retryAt;

    public RequestRefused(Refusal refusal, BusinessProfile business, Duration wait) {
        this(refusal, business, Instant.now().plus(wait));
    }

    public RequestRefused(Refusal refusal, BusinessProfile business, Instant retryAt) {
        super(refusal.name());
        this.refusal = refusal;
        this.business = business;
        this.retryAt = retryAt;
    }

    public Refusal refusal() {
        return refusal;
    }

    BusinessProfile business() {
        return business;
    }

    Instant retryAt() {
        return retryAt;
    }
}
