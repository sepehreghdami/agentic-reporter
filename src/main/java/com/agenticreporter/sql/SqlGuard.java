package com.agenticreporter.sql;

import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import com.agenticreporter.sql.CheckedQuery.NameCondition;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.select.Select;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Checks a query of the model before it runs (docs/ARCHITECTURE.md, "The SQL guard"). It reads the query with a real SQL parser, and
 * what it does not know is refused. The guard is the first of several layers: the database refuses the same things.
 */
@Component
public class SqlGuard {

    private static final int MAX_LENGTH = 8_000;
    private static final int MAX_NESTING = 60;
    /** A letter directly before a quote gives the text another meaning, such as E'...' with its backslashes. */
    private static final Pattern PREFIXED_TEXT = Pattern.compile("(?i)(?<![a-z_])(?!(?:date|time|timestamp|interval)')[a-z_&]+'");

    private final ViewCatalog catalog;

    SqlGuard(ViewCatalog catalog) {
        this.catalog = catalog;
    }

    public CheckedQuery check(String sql, boolean seesCosts) {
        if (sql == null || sql.isBlank()) {
            throw refused("The query is empty");
        }
        if (sql.length() > MAX_LENGTH) {
            throw refused("The query is longer than %d characters".formatted(MAX_LENGTH));
        }
        checkText(sql);
        Select select = parse(sql);
        QueryInspector inspector = new QueryInspector(catalog, seesCosts, MAX_NESTING);
        inspector.inspect(select);
        return new CheckedQuery(select.toString(), inspector.hasDateFilter(), List.copyOf(inspector.names()), inspector.pattern());
    }

    /**
     * The parser and PostgreSQL must see the end of every text at the same place. Otherwise a part of the "text" would
     * run as SQL.
     */
    private static void checkText(String sql) {
        if (sql.indexOf('\\') >= 0) {
            throw refused("No backslash is allowed");
        }
        StringBuilder outside = new StringBuilder(sql.length());
        char open = 0;
        for (char c : sql.toCharArray()) {
            if (open == 0) {
                outside.append(c);
                open = c == '\'' || c == '"' ? c : 0;
            } else if (c == open) {
                open = 0;
                outside.append(c == '\'' ? " " : c);                 // the closing quote is not the beginning of a text
            }
        }
        if (open != 0) {
            throw refused("A quote is not closed");
        }
        if (outside.indexOf("$") >= 0) {
            throw refused("No $ is allowed. Write texts in plain quotes");
        }
        if (PREFIXED_TEXT.matcher(outside).find()) {
            throw refused("Write texts in plain quotes, without a letter before them");
        }
    }

    private static Select parse(String sql) {
        Statements statements;
        try {
            statements = CCJSqlParserUtil.parseStatements(sql);
        } catch (JSQLParserException | RuntimeException e) {
            throw new ReportException(ReportError.SQL_NOT_ALLOWED, "This is not a query that can be read: " + firstLine(e), e);
        }
        if (statements == null || statements.size() != 1) {
            throw refused("Send exactly one SELECT");
        }
        Statement statement = statements.getFirst();
        if (!(statement instanceof Select select)) {
            throw refused("Only SELECT is allowed");
        }
        return select;
    }

    static ReportException refused(String reason) {
        return new ReportException(ReportError.SQL_NOT_ALLOWED, reason);
    }

    private static String firstLine(Exception e) {
        Throwable cause = e.getCause() == null ? e : e.getCause();
        return String.valueOf(cause.getMessage()).lines().findFirst().orElse("syntax error");
    }

    /** The positions of the parser in the text are no part of the query. */
    static boolean isPosition(Class<?> type) {
        return type.getName().startsWith("net.sf.jsqlparser.parser.");
    }
}
