package com.agenticreporter.answer;

import com.agenticreporter.conversation.AnswerKind;
import com.agenticreporter.reports.Label;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * What the owner gets.
 *
 * @param label      null if the answer has no figures
 * @param question   what the assistant asks back, or null
 * @param options    the choices for this question, or null
 * @param answeredOn the day of the first answer if a stored answer is shown again, or null
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Answer(UUID runId, AnswerKind kind, Label label, List<Block> blocks, String question, List<String> options, LocalDate answeredOn) {

    public static Answer of(UUID runId, AnswerKind kind, Label label, List<Block> blocks) {
        return new Answer(runId, kind, label, blocks, null, null, null);
    }

    public static Answer clarification(UUID runId, String question, List<String> options) {
        return new Answer(runId, AnswerKind.CLARIFICATION, null, List.of(), question, options, null);
    }

    public Answer shownAgain(UUID newRunId, LocalDate day) {
        return new Answer(newRunId, kind, label, blocks, question, options, day);
    }
}
