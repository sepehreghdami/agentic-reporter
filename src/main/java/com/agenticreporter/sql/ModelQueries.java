package com.agenticreporter.sql;

import com.agenticreporter.data.LockedDatabase;
import com.agenticreporter.data.QueryRows;
import com.agenticreporter.data.ReportsDatabaseException;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.Column;
import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.reports.Label;
import com.agenticreporter.reports.NameDirectory;
import com.agenticreporter.reports.NameMatcher;
import com.agenticreporter.reports.QueryResult;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Runs the queries of the model: first the guard, then the lock, and at the end notes about typical mistakes. */
@Service
public class ModelQueries {

    /**
     * @param executed the SQL that really ran
     * @param pattern  the query without its values
     */
    public record Outcome(QueryResult result, String executed, String pattern) {
    }

    private static final Logger log = LoggerFactory.getLogger(ModelQueries.class);
    private static final Pattern UNKNOWN_COLUMN = Pattern.compile("column \"?(\\w+)\"? does not exist");

    private final SqlGuard guard;
    private final LockedDatabase database;
    private final NameDirectory names;

    ModelQueries(SqlGuard guard, LockedDatabase database, NameDirectory names) {
        this.guard = guard;
        this.database = database;
        this.names = names;
    }

    public Outcome run(String sql, AccessScope scope) {
        CheckedQuery query = guard.check(sql, scope.seesCosts());
        QueryRows rows = execute(query, scope);
        List<Column> columns = new ArrayList<>();
        for (int i = 0; i < rows.columns().size(); i++) {
            columns.add(new Column(rows.columns().get(i), kindOf(rows, i)));
        }
        return new Outcome(new QueryResult(Label.COMPUTED, columns, rows.rows(), rows.complete(), notes(query, scope)), query.sql(), query.pattern());
    }

    private QueryRows execute(CheckedQuery query, AccessScope scope) {
        try {
            return database.queryOfModel(scope, query.sql());
        } catch (ReportsDatabaseException e) {
            throw switch (e.reason()) {
                case TIMEOUT -> new ReportException(ReportError.TIMEOUT, "The query took too long. Filter every view on business_date, or choose a shorter period or fewer groups", e);
                case TOO_LARGE -> new ReportException(ReportError.SQL_ERROR, "The query or its result is too large. Ask for less", e);
                case REJECTED -> new ReportException(ReportError.SQL_ERROR, "PostgreSQL says: " + e.getMessage() + hint(e.getMessage(), query.sql()), e);
                case UNAVAILABLE -> {
                    log.warn("The database for reports does not answer", e);
                    yield new ReportException(ReportError.TEMPORARILY_UNAVAILABLE, "The database for reports does not answer at the moment", e);
                }
            };
        }
    }

    /** PostgreSQL only says that the column does not exist. A small model then repeats the same mistake. */
    private static String hint(String message, String sql) {
        Matcher unknown = UNKNOWN_COLUMN.matcher(String.valueOf(message));
        boolean isOwnName = unknown.find() && Pattern.compile("(?i)\\bAS\\s+\"?" + Pattern.quote(unknown.group(1)) + "\\b").matcher(sql).find();
        return isOwnName ? ". You gave this name with AS. It cannot be used in WHERE, HAVING or inside a calculation, also not in ORDER BY. Put the query into WITH and use the name outside" : "";
    }

    private List<String> notes(CheckedQuery query, AccessScope scope) {
        List<String> notes = new ArrayList<>();
        if (!query.hasDateFilter()) {
            notes.add("The query has no date filter");
        }
        if (!query.names().isEmpty()) {
            List<NameDirectory.Entry> known = names.all(scope);
            query.names().stream().distinct().forEach(condition -> {
                List<String> ofKind = known.stream().filter(entry -> entry.kind().equals(condition.column())).map(NameDirectory.Entry::name).distinct().toList();
                if (!ofKind.contains(condition.value())) {
                    List<String> close = NameMatcher.close(condition.value(), ofKind);
                    notes.add("There is no %s named %s. %s".formatted(condition.column(), condition.value(),
                            close.isEmpty() ? "Use lookup" : "Close: " + String.join(", ", close)));
                }
            });
        }
        return notes;
    }

    private static ColumnKind kindOf(QueryRows rows, int column) {
        Object first = rows.rows().stream().map(row -> row.get(column)).filter(Objects::nonNull).findFirst().orElse(null);
        return switch (first) {
            case Number ignored when ColumnKind.isNameOfIdentifier(rows.columns().get(column)) -> ColumnKind.TEXT;
            case Number ignored -> ColumnKind.isNameOfPercentage(rows.columns().get(column)) ? ColumnKind.PERCENT : ColumnKind.NUMBER;
            case LocalDate ignored -> ColumnKind.DATE;
            case OffsetDateTime ignored -> ColumnKind.TIME;
            case Temporal ignored -> ColumnKind.TIME;
            case null, default -> ColumnKind.TEXT;
        };
    }
}
