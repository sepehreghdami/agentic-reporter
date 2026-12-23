package com.agenticreporter.conversation;

import com.agenticreporter.identity.AccessScope;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The conversations of the users. Every query names the user, so nobody reaches the conversation of somebody else. */
@Repository
public class Conversations {

    public record Summary(UUID id, String firstQuestion, Instant lastUsedAt) {
    }

    private final JdbcClient database;
    private final ConversationProperties properties;

    Conversations(JdbcClient database, ConversationProperties properties) {
        this.database = database;
        this.properties = properties;
    }

    public UUID open(AccessScope scope) {
        return database.sql("INSERT INTO conversation (tenant_id, user_id) VALUES (:tenant, :user) RETURNING id")
                .param("tenant", scope.business().id()).param("user", scope.userId()).query(UUID.class).single();
    }

    /** @return false if this user has no such conversation */
    public boolean use(UUID id, AccessScope scope) {
        return database.sql("UPDATE conversation SET last_used_at = now() WHERE id = :id AND user_id = :user")
                .param("id", id).param("user", scope.userId()).update() == 1;
    }

    public List<Summary> latest(AccessScope scope, int limit) {
        return database.sql("""
                        SELECT c.id, c.last_used_at, (SELECT r.question FROM run r WHERE r.conversation_id = c.id ORDER BY r.started_at LIMIT 1) AS first_question
                        FROM conversation c WHERE c.user_id = :user AND EXISTS (SELECT 1 FROM run r WHERE r.conversation_id = c.id)
                        ORDER BY c.last_used_at DESC LIMIT :limit""")
                .param("user", scope.userId()).param("limit", limit)
                .query((row, n) -> new Summary(row.getObject("id", UUID.class), row.getString("first_question"), row.getTimestamp("last_used_at").toInstant())).list();
    }

    /** The last answered questions, the oldest first. The model needs them to understand "and in North?". */
    public List<Exchange> history(UUID conversationId, int limit) {
        return database.sql("""
                        SELECT question, draft FROM (
                            SELECT question, draft, started_at FROM run
                            WHERE conversation_id = :id AND status = 'DONE' AND draft IS NOT NULL ORDER BY started_at DESC LIMIT :limit) latest
                        ORDER BY started_at""")
                .param("id", conversationId).param("limit", limit)
                .query((row, n) -> new Exchange(row.getString("question"), row.getString("draft"))).list();
    }

    /** With a question go its steps, its results and its place in a ticket. The ticket itself stays. */
    @Scheduled(fixedDelayString = "PT6H")
    @Transactional
    public void deleteExpired() {
        String expired = "last_used_at < now() - make_interval(secs => :seconds)";
        long seconds = properties.keep().toSeconds();
        database.sql("DELETE FROM run WHERE conversation_id IN (SELECT id FROM conversation WHERE " + expired + ")").param("seconds", seconds).update();
        database.sql("DELETE FROM conversation c WHERE " + expired + " AND NOT EXISTS (SELECT 1 FROM run r WHERE r.conversation_id = c.id)").param("seconds", seconds).update();
    }
}
