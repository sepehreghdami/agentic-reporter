package com.agenticreporter.admin;

import com.agenticreporter.conversation.RunSteps;
import com.agenticreporter.conversation.StepRecord;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Answers that our own staff should read to judge the quality. The results with the figures of a business are not shown. */
@Repository
class AnswerReview {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Entry(UUID runId, long businessId, String question, String status, String kind, String label, String draft, String errorCode, Integer rating, String ratingComment,
                 String guideVersion, String model, int modelCalls, BigDecimal costInDollars, Instant startedAt, Instant finishedAt) {
    }

    record Details(Entry run, List<StepRecord> steps) {
    }

    private static final String SELECT = "SELECT * FROM run WHERE status <> 'RUNNING' AND started_at > now() - interval '30 days'";

    private final JdbcClient database;
    private final RunSteps steps;

    AnswerReview(JdbcClient database, RunSteps steps) {
        this.database = database;
        this.steps = steps;
    }

    List<Entry> badlyRated(int limit) {
        return database.sql(SELECT + " AND rating = -1 ORDER BY started_at DESC LIMIT :limit").param("limit", limit).query(AnswerReview::read).list();
    }

    List<Entry> random(int limit) {
        return database.sql(SELECT + " AND model IS NOT NULL ORDER BY random() LIMIT :limit").param("limit", limit).query(AnswerReview::read).list();
    }

    Optional<Details> find(UUID runId) {
        return database.sql("SELECT * FROM run WHERE id = :id").param("id", runId).query(AnswerReview::read).optional().map(run -> new Details(run, steps.of(runId)));
    }

    private static Entry read(ResultSet row, int number) throws SQLException {
        var finished = row.getTimestamp("finished_at");
        return new Entry(row.getObject("id", UUID.class), row.getLong("tenant_id"), row.getString("question"), row.getString("status"), row.getString("kind"),
                row.getString("label"), row.getString("draft"), row.getString("error_code"), row.getObject("rating", Integer.class), row.getString("rating_comment"),
                row.getString("guide_version"), row.getString("model"), row.getInt("model_calls"), row.getBigDecimal("cost_usd"),
                row.getTimestamp("started_at").toInstant(), finished == null ? null : finished.toInstant());
    }
}
