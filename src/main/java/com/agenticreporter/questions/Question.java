package com.agenticreporter.questions;

import com.agenticreporter.identity.AccessScope;

import java.util.UUID;

/**
 * What a user asks.
 *
 * @param conversationId null for the first question of a new conversation
 * @param requestKey     the same key never starts a second run; may be null
 */
record Question(AccessScope scope, UUID conversationId, String text, String requestKey) {

    boolean isFirst() {
        return conversationId == null;
    }
}
