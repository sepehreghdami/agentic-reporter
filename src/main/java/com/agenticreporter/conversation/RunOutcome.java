package com.agenticreporter.conversation;

import com.agenticreporter.reports.Label;

/**
 * What is stored when a run is done.
 *
 * @param draft     the model's text with its placeholders, or null
 * @param answer    the answer as JSON
 * @param answerKey the key under which this answer may be used again, or null
 * @param periods   the periods of a certified answer as JSON, or null
 */
public record RunOutcome(AnswerKind kind, Label label, String draft, String answer, String answerKey, String periods) {
}
