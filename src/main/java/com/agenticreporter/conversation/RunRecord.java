package com.agenticreporter.conversation;

import java.time.Instant;
import java.util.UUID;

/**
 * A run as it is stored.
 *
 * @param answer the finished answer as JSON, or null
 */
public record RunRecord(UUID id, UUID conversationId, long userId, String question, RunStatus status, String answer, FailureReason failure,
                        Instant startedAt, Instant finishedAt, Integer rating) {
}
