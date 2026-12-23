package com.agenticreporter.conversation;

import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.BusinessProfile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The questions and their states. Every change of the state asks for RUNNING first, so only the first one wins. */
@Repository
public class Runs {

    private static final String COLUMNS = "id, conversation_id, user_id, question, status, answer, error_code, started_at, finished_at, rating";

    private final JdbcClient database;

    Runs(JdbcClient database) {
        this.database = database;
    }

    /** Fails with a DuplicateKeyException if a question of this user is still running, or if the key was used before. */
    public UUID start(NewRun run) {
        return database.sql("""
                        INSERT INTO run (conversation_id, tenant_id, user_id, request_key, question, access, guide_version, model)
                        VALUES (:conversation, :tenant, :user, :key, :question, CAST(:access AS jsonb), :guide, :model) RETURNING id""")
                .param("conversation", run.conversationId()).param("tenant", run.tenantId()).param("user", run.userId()).param("key", run.requestKey())
                .param("question", run.question()).param("access", run.access()).param("guide", run.guideVersion()).param("model", run.model())
                .query(UUID.class).single();
    }

    /** @return false if the run has already ended, for example because the owner has stopped it */
    public boolean finish(UUID id, RunOutcome outcome, RunCost cost) {
        return database.sql("""
                        UPDATE run SET status = 'DONE', kind = :kind, label = :label, draft = :draft, answer = CAST(:answer AS jsonb), answer_key = :key,
                               periods = CAST(:periods AS jsonb), model_calls = :calls, input_tokens = :input, cached_tokens = :cached, output_tokens = :output,
                               cost_usd = :dollars, finished_at = now()
                        WHERE id = :id AND status = 'RUNNING'""")
                .param("id", id).param("kind", outcome.kind().name()).param("label", outcome.label() == null ? null : outcome.label().name())
                .param("draft", outcome.draft()).param("answer", outcome.answer()).param("key", outcome.answerKey()).param("periods", outcome.periods())
                .param("calls", cost.modelCalls()).param("input", cost.inputTokens()).param("cached", cost.cachedTokens()).param("output", cost.outputTokens())
                .param("dollars", cost.dollars()).update() == 1;
    }

    /** @param answer the tables that were found so far, as JSON, or null */
    public boolean fail(UUID id, FailureReason reason, String answer, RunCost cost) {
        return database.sql("""
                        UPDATE run SET status = 'FAILED', error_code = :reason, answer = CAST(:answer AS jsonb), model_calls = :calls, input_tokens = :input,
                               cached_tokens = :cached, output_tokens = :output, cost_usd = :dollars, finished_at = now()
                        WHERE id = :id AND status = 'RUNNING'""")
                .param("id", id).param("reason", reason.name()).param("answer", answer).param("calls", cost.modelCalls()).param("input", cost.inputTokens())
                .param("cached", cost.cachedTokens()).param("output", cost.outputTokens()).param("dollars", cost.dollars()).update() == 1;
    }

    /** A stopped run has cost money too. */
    public void addCost(UUID id, RunCost cost) {
        database.sql("""
                        UPDATE run SET model_calls = :calls, input_tokens = :input, cached_tokens = :cached, output_tokens = :output, cost_usd = :dollars WHERE id = :id""")
                .param("id", id).param("calls", cost.modelCalls()).param("input", cost.inputTokens()).param("cached", cost.cachedTokens())
                .param("output", cost.outputTokens()).param("dollars", cost.dollars()).update();
    }

    public boolean cancel(UUID id, AccessScope scope) {
        return database.sql("UPDATE run SET status = 'CANCELLED', finished_at = now() WHERE id = :id AND user_id = :user AND status = 'RUNNING'")
                .param("id", id).param("user", scope.userId()).update() == 1;
    }

    public boolean isRunning(UUID id) {
        return database.sql("SELECT status = 'RUNNING' FROM run WHERE id = :id").param("id", id).query(Boolean.class).optional().orElse(false);
    }

    /** Empty for a run of somebody else, so nobody can find out which ids exist. */
    public Optional<RunRecord> find(UUID id, AccessScope scope) {
        return database.sql("SELECT " + COLUMNS + " FROM run WHERE id = :id AND user_id = :user")
                .param("id", id).param("user", scope.userId()).query(Runs::read).optional();
    }

    public Optional<RunRecord> findByRequestKey(String key, AccessScope scope) {
        return database.sql("SELECT " + COLUMNS + " FROM run WHERE request_key = :key AND user_id = :user")
                .param("key", key).param("user", scope.userId()).query(Runs::read).optional();
    }

    public List<RunRecord> ofConversation(UUID conversationId, AccessScope scope) {
        return database.sql("SELECT " + COLUMNS + " FROM run WHERE conversation_id = :id AND user_id = :user ORDER BY started_at")
                .param("id", conversationId).param("user", scope.userId()).query(Runs::read).list();
    }

    /** A badly rated answer is never used again, no matter which of the runs that showed it was rated. */
    @Transactional
    public boolean rate(UUID id, AccessScope scope, int rating, String comment) {
        boolean rated = database.sql("UPDATE run SET rating = :rating, rating_comment = :comment WHERE id = :id AND user_id = :user AND status = 'DONE'")
                .param("id", id).param("user", scope.userId()).param("rating", rating).param("comment", comment).update() == 1;
        if (rated && rating < 0) {
            database.sql("UPDATE run SET answer_key = NULL WHERE answer_key = (SELECT answer_key FROM run WHERE id = :id)").param("id", id).update();
        }
        return rated;
    }

    /** The latest answer with this key whose results still exist. */
    public Optional<ReusableAnswer> findReusable(String answerKey) {
        return database.sql("""
                        SELECT id, draft, answer, periods FROM run
                        WHERE answer_key = :key AND status = 'DONE' AND NOT EXISTS (
                            SELECT 1 FROM run_step s LEFT JOIN run_result r ON r.run_id = s.run_id AND r.result_id = s.result_id AND r.expires_at > now()
                            WHERE s.run_id = run.id AND s.result_id IS NOT NULL AND r.run_id IS NULL)
                        ORDER BY started_at DESC LIMIT 1""")
                .param("key", answerKey)
                .query((row, n) -> new ReusableAnswer(row.getObject("id", UUID.class), row.getString("draft"), row.getString("answer"), row.getString("periods"))).optional();
    }

    /** What a business has used today and what is running now. Quick questions and stored answers need no model and do not count. */
    public BusinessUsage usageOf(BusinessProfile business) {
        return database.sql("""
                        SELECT count(*) FILTER (WHERE status = 'RUNNING') AS running, count(*) FILTER (WHERE today) AS questions,
                               coalesce(sum(cost_usd) FILTER (WHERE today), 0) AS dollars
                        FROM (SELECT status, cost_usd, started_at >= date_trunc('day', now(), :zone) AS today FROM run
                              WHERE tenant_id = :tenant AND model IS NOT NULL AND started_at >= now() - interval '2 days') latest""")
                .param("zone", business.timeZone().getId()).param("tenant", business.id())
                .query((row, n) -> new BusinessUsage(row.getInt("running"), row.getInt("questions"), row.getBigDecimal("dollars"))).single();
    }

    /** Runs whose application copy has stopped. No copy works on a question for so long. */
    public int failAbandoned(Duration longerThan) {
        return database.sql("""
                        UPDATE run SET status = 'FAILED', error_code = 'INTERRUPTED', finished_at = now()
                        WHERE status = 'RUNNING' AND started_at < now() - make_interval(secs => :seconds)""")
                .param("seconds", longerThan.toSeconds()).update();
    }

    private static RunRecord read(ResultSet row, int number) throws SQLException {
        String failure = row.getString("error_code");
        Timestamp finished = row.getTimestamp("finished_at");
        return new RunRecord(row.getObject("id", UUID.class), row.getObject("conversation_id", UUID.class), row.getLong("user_id"), row.getString("question"),
                RunStatus.valueOf(row.getString("status")), row.getString("answer"), failure == null ? null : FailureReason.valueOf(failure),
                row.getTimestamp("started_at").toInstant(), finished == null ? null : finished.toInstant(), row.getObject("rating", Integer.class));
    }
}
