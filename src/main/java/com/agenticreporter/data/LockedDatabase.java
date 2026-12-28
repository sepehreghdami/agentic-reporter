package com.agenticreporter.data;

import com.agenticreporter.identity.AccessScope;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * The only way to business data. Every query runs in its own read-only transaction with the access card of the user, and
 * PostgreSQL shows only the rows that fit the card (docs/ARCHITECTURE.md, "The lock"). Ready-made reports and the queries of the model
 * both come through here.
 */
public class LockedDatabase {

    private final AccessCards cards;
    private final DataSource withCosts;
    private final DataSource withoutCosts;
    private final int timeoutSeconds;
    private final int maxRows;

    LockedDatabase(AccessCards cards, DataSource withCosts, DataSource withoutCosts, Duration queryTimeout, int maxRows) {
        this.cards = cards;
        this.withCosts = withCosts;
        this.withoutCosts = withoutCosts;
        this.timeoutSeconds = Math.toIntExact(queryTimeout.toSeconds());
        this.maxRows = maxRows;
    }

    /** Runs a query of our own code. */
    public QueryRows query(AccessScope scope, SqlQuery query) {
        return inLockedTransaction(scope, connection -> {
            try (PreparedStatement statement = connection.prepareStatement(query.text())) {
                for (int i = 0; i < query.parameters().size(); i++) {
                    statement.setObject(i + 1, query.parameters().get(i));
                }
                limit(statement);
                try (ResultSet rows = statement.executeQuery()) {
                    return read(rows);
                }
            }
        });
    }

    /**
     * Runs a query that the model has written. The text is only a parameter here and is never sent as a statement:
     * inside {@code open_query} PostgreSQL accepts exactly one SELECT.
     */
    public QueryRows queryOfModel(AccessScope scope, String select) {
        return inLockedTransaction(scope, connection -> {
            String cursor = openCursor(connection, select);
            try (Statement fetch = connection.createStatement()) {
                limit(fetch);
                try (ResultSet rows = fetch.executeQuery("FETCH ALL FROM \"" + cursor + "\"")) {
                    return read(rows);
                }
            }
        });
    }

    private String openCursor(Connection connection, String select) throws SQLException {
        try (PreparedStatement open = connection.prepareStatement("SELECT open_query(?)")) {
            open.setString(1, select);
            open.setQueryTimeout(timeoutSeconds);
            try (ResultSet result = open.executeQuery()) {
                result.next();
                return result.getString(1);
            }
        }
    }

    private QueryRows inLockedTransaction(AccessScope scope, Work work) {
        String card = cards.issue(scope);
        try (Connection connection = (scope.seesCosts() ? withCosts : withoutCosts).getConnection()) {
            connection.setAutoCommit(false);
            connection.setReadOnly(true);
            try {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("SET LOCAL app.card = '" + card + "'");       // gone at the end of the transaction
                }
                return work.run(connection);
            } finally {
                if (!connection.isClosed()) {                                       // the driver closes it when a result is too large
                    connection.rollback();
                }
            }
        } catch (SQLException e) {
            throw ReportsDatabaseException.of(e);
        }
    }

    private void limit(Statement statement) throws SQLException {
        statement.setQueryTimeout(timeoutSeconds);                                  // the timer of the driver; SQL cannot switch it off
        statement.setMaxRows(maxRows + 1);                                          // one more shows that there are more
    }

    private QueryRows read(ResultSet result) throws SQLException {
        ResultSetMetaData meta = result.getMetaData();
        List<String> columns = new ArrayList<>(meta.getColumnCount());
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            columns.add(meta.getColumnLabel(i));
        }
        List<List<Object>> rows = new ArrayList<>();
        while (result.next()) {
            if (rows.size() == maxRows) {
                return new QueryRows(columns, rows, false);
            }
            List<Object> row = new ArrayList<>(columns.size());
            for (int i = 1; i <= columns.size(); i++) {
                row.add(CellReader.read(result, i));
            }
            rows.add(row);
        }
        return new QueryRows(columns, rows, true);
    }

    private interface Work {
        QueryRows run(Connection connection) throws SQLException;
    }
}
