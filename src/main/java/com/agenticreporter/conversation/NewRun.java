package com.agenticreporter.conversation;

import java.util.UUID;

/**
 * @param requestKey   the same key never starts a second run; may be null
 * @param access       what the user may see at this moment, as JSON
 * @param guideVersion null for a run without a model
 * @param model        null for a run without a model
 */
public record NewRun(UUID conversationId, long tenantId, long userId, String requestKey, String question, String access, String guideVersion, String model) {
}
