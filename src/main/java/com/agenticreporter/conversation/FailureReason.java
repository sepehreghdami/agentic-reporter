package com.agenticreporter.conversation;

/** Why a run ended without an answer. */
public enum FailureReason {
    LIMIT_REACHED, MODEL_UNAVAILABLE, INTERRUPTED, INTERNAL
}
