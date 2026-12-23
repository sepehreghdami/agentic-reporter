package com.agenticreporter.reports;

import com.agenticreporter.data.LockedDatabase;
import com.agenticreporter.data.QueryRows;
import com.agenticreporter.data.ReportsDatabaseException;
import com.agenticreporter.data.SqlQuery;
import com.agenticreporter.identity.AccessScope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/** Runs the query of a ready-made report behind the access lock. */
@Component
public class QueryRunner {

    private static final Logger log = LoggerFactory.getLogger(QueryRunner.class);

    private final LockedDatabase database;

    QueryRunner(LockedDatabase database) {
        this.database = database;
    }

    /** @param columns the columns of the query, in the same order */
    public QueryResult run(AccessScope scope, SqlQuery query, List<Column> columns) {
        try {
            QueryRows result = database.query(scope, query);
            return new QueryResult(Label.CERTIFIED, columns, result.rows(), result.complete(), List.of());
        } catch (ReportsDatabaseException e) {
            throw translate(e);
        }
    }

    private static ReportException translate(ReportsDatabaseException e) {
        return switch (e.reason()) {
            case TIMEOUT -> new ReportException(ReportError.TIMEOUT, "The report took too long. Choose a shorter period or fewer groups", e);
            case TOO_LARGE -> new ReportException(ReportError.RANGE_TOO_LONG, "The result is too large. Choose a shorter period", e);
            case UNAVAILABLE -> {
                log.warn("The database for reports does not answer", e);
                yield new ReportException(ReportError.TEMPORARILY_UNAVAILABLE, "The database for reports does not answer at the moment", e);
            }
            case REJECTED -> throw new IllegalStateException("PostgreSQL does not accept the query of a report", e);
        };
    }
}
