package com.agenticreporter.conversation;

import java.util.UUID;

/** An answer that may be shown again, if its periods and its data are still the same. */
public record ReusableAnswer(UUID runId, String draft, String answer, String periods) {
}
