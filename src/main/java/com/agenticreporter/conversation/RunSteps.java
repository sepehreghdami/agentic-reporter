package com.agenticreporter.conversation;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

/** Every tool call of a run. The owner sees them as progress and later under "How was this calculated?". */
@Repository
public class RunSteps {

    private final JdbcClient database;

    RunSteps(JdbcClient database) {
        this.database = database;
    }

    public void begin(UUID runId, int step, String tool, String purpose, String input) {
        database.sql("INSERT INTO run_step (run_id, step, tool, purpose, input) VALUES (:run, :step, :tool, :purpose, CAST(:input AS jsonb))")
                .param("run", runId).param("step", step).param("tool", tool).param("purpose", purpose).param("input", input).update();
    }

    public void succeed(UUID runId, int step, String executed, String resultId, Integer rows, long durationMs) {
        database.sql("""
                        UPDATE run_step SET status = 'OK', executed = :executed, result_id = :result, row_count = :rows, duration_ms = :duration
                        WHERE run_id = :run AND step = :step""")
                .param("run", runId).param("step", step).param("executed", executed).param("result", resultId).param("rows", rows)
                .param("duration", durationMs).update();
    }

    public void fail(UUID runId, int step, String errorCode, long durationMs) {
        database.sql("UPDATE run_step SET status = 'ERROR', error_code = :error, duration_ms = :duration WHERE run_id = :run AND step = :step")
                .param("run", runId).param("step", step).param("error", errorCode).param("duration", durationMs).update();
    }

    public void copy(UUID fromRun, UUID toRun) {
        database.sql("""
                        INSERT INTO run_step (run_id, step, tool, purpose, input, executed, result_id, row_count, status, error_code, duration_ms)
                        SELECT :to, step, tool, purpose, input, executed, result_id, row_count, status, error_code, duration_ms FROM run_step WHERE run_id = :from""")
                .param("from", fromRun).param("to", toRun).update();
    }

    public List<StepRecord> of(UUID runId) {
        return database.sql("SELECT * FROM run_step WHERE run_id = :run ORDER BY step").param("run", runId).query(RunSteps::read).list();
    }

    private static StepRecord read(ResultSet row, int number) throws SQLException {
        return new StepRecord(row.getInt("step"), row.getString("tool"), row.getString("purpose"), row.getString("input"), row.getString("executed"),
                row.getString("result_id"), row.getObject("row_count", Integer.class), row.getString("status"), row.getString("error_code"),
                row.getObject("duration_ms", Integer.class));
    }
}
