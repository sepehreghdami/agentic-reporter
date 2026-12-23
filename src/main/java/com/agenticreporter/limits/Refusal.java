package com.agenticreporter.limits;

import org.springframework.http.HttpStatus;

/** Why a request is refused before any work begins. The texts for the owner are in messages.properties. */
public enum Refusal {

    ALREADY_RUNNING(HttpStatus.CONFLICT),
    TOO_FAST(HttpStatus.TOO_MANY_REQUESTS),
    BUSINESS_BUSY(HttpStatus.TOO_MANY_REQUESTS),
    DAILY_LIMIT(HttpStatus.TOO_MANY_REQUESTS),
    SYSTEM_BUSY(HttpStatus.SERVICE_UNAVAILABLE),
    MODEL_DOWN(HttpStatus.SERVICE_UNAVAILABLE);

    private final HttpStatus status;

    Refusal(HttpStatus status) {
        this.status = status;
    }

    HttpStatus status() {
        return status;
    }
}
