package com.agenticreporter.conversation;

/**
 * One tool call as it is stored.
 *
 * @param input    what the model asked for, as JSON
 * @param executed the SQL that really ran, or null
 * @param status   RUNNING, OK or ERROR
 */
public record StepRecord(int step, String tool, String purpose, String input, String executed, String resultId, Integer rowCount,
                         String status, String errorCode, Integer durationMs) {
}
