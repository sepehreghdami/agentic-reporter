package com.agenticreporter.conversation;

public enum AnswerKind {
    /** An answer with figures. */
    ANSWER,
    /** The assistant asks the owner back. */
    CLARIFICATION,
    /** Text without figures, for example after a question about something else. */
    MESSAGE
}
