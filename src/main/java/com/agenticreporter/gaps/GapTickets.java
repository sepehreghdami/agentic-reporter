package com.agenticreporter.gaps;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Collects what the assistant could not do well. A gap has one ticket, however often it occurs (docs/ARCHITECTURE.md, "Gap tickets"). */
@Repository
public class GapTickets {

    /** @param questions how many questions met this gap in the last 30 days */
    public record Ticket(long id, GapKind kind, String key, String title, String team, String status, int questions, int businesses, Instant firstSeenAt, Instant lastSeenAt) {
    }

    /** One unusual question is no reason to build a report. */
    private static final int QUESTIONS_FOR_A_REPORT = 5;

    private final JdbcClient database;

    GapTickets(JdbcClient database) {
        this.database = database;
    }

    /** @return the number of the ticket */
    @Transactional
    public long record(GapKind kind, String key, String title, String team, UUID runId) {
        long ticket = database.sql("""
                        INSERT INTO gap_ticket (kind, gap_key, title, team) VALUES (:kind, :key, :title, :team)
                        ON CONFLICT (kind, gap_key) DO UPDATE SET last_seen_at = now() RETURNING id""")
                .param("kind", kind.name()).param("key", key).param("title", title).param("team", team).query(Long.class).single();
        database.sql("INSERT INTO gap_ticket_run (ticket_id, run_id) VALUES (:ticket, :run) ON CONFLICT DO NOTHING").param("ticket", ticket).param("run", runId).update();
        return ticket;
    }

    /** What the product team should see: all missing data, and the missing reports that many questions needed. */
    public List<Ticket> open() {
        return database.sql("""
                        SELECT t.*, count(r.id) AS questions, count(DISTINCT r.tenant_id) AS businesses
                        FROM gap_ticket t
                        LEFT JOIN gap_ticket_run l ON l.ticket_id = t.id
                        LEFT JOIN run r ON r.id = l.run_id AND r.started_at > now() - interval '30 days'
                        WHERE t.status IN ('OPEN', 'PLANNED')
                        GROUP BY t.id
                        HAVING t.kind = 'MISSING_DATA' OR count(r.id) >= :enough
                        ORDER BY questions DESC, t.id""")
                .param("enough", QUESTIONS_FOR_A_REPORT)
                .query((row, n) -> new Ticket(row.getLong("id"), GapKind.valueOf(row.getString("kind")), row.getString("gap_key"), row.getString("title"), row.getString("team"),
                        row.getString("status"), row.getInt("questions"), row.getInt("businesses"), row.getTimestamp("first_seen_at").toInstant(),
                        row.getTimestamp("last_seen_at").toInstant())).list();
    }

    public boolean setStatus(long id, String status) {
        return database.sql("UPDATE gap_ticket SET status = :status WHERE id = :id").param("status", status).param("id", id).update() == 1;
    }
}
