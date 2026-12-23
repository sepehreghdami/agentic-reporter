package com.agenticreporter.questions;

import com.agenticreporter.conversation.FailureReason;
import com.agenticreporter.conversation.RunStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * A run as the page gets it.
 *
 * @param answer  the answer; for a failed run the tables that were found so far
 * @param message why a failed run has no answer, in the language of the business
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
record RunView(UUID runId, UUID conversationId, String question, RunStatus status, JsonNode answer, FailureReason reason, String message,
               Instant startedAt, Instant finishedAt, Integer rating) {
}
