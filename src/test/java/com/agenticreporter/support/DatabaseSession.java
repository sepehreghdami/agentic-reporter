package com.agenticreporter.support;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.StringJoiner;

/**
 * A connection of one database user for tests of the access lock. Every question runs in its own read-only transaction
 * with an access card. The answer is the result as text, "no rows", or the code of the error that PostgreSQL gives.
 */
public final class DatabaseSession implements AutoCloseable {

    private final Connection connection;

    private DatabaseSession(Connection connection) {
        this.connection = connection;
    }

    public static DatabaseSession of(String user) throws SQLException {
        return new DatabaseSession(TestDatabase.connect(user));
    }

    /** A signed card for this content, or null if PostgreSQL does not accept the content. */
    public static String card(String content) throws SQLException {
        try (Connection app = TestDatabase.connect("reporter_app"); PreparedStatement issue = app.prepareStatement("SELECT card.issue(?)")) {
            issue.setString(1, content);
            try (ResultSet row = issue.executeQuery()) {
                row.next();
                return row.getString(1);
            }
        }
    }

    /** Sends the text as it is, also if it contains several statements. The answer is the result of the last one. */
    public String ask(String card, String sql) throws SQLException {
        return inTransaction(card, statement -> {
            boolean hasRows = statement.execute(sql);
            String last = "done";
            while (hasRows || statement.getUpdateCount() != -1) {
                if (hasRows) {
                    last = text(statement.getResultSet());
                }
                hasRows = statement.getMoreResults();
            }
            return last;
        });
    }

    /** Sends the text the way a query of the model takes: as a parameter of open_query. */
    public String askAsModel(String card, String sql) throws SQLException {
        return inTransaction(card, statement -> {
            try (PreparedStatement open = connection.prepareStatement("SELECT ai.open_query(?)")) {
                open.setString(1, sql);
                try (ResultSet row = open.executeQuery()) {
                    row.next();
                    return text(statement.executeQuery("FETCH ALL FROM \"" + row.getString(1) + "\""));
                }
            }
        });
    }

    private String inTransaction(String card, Question question) throws SQLException {
        connection.setAutoCommit(false);
        connection.setReadOnly(true);
        try (Statement statement = connection.createStatement()) {
            if (card != null) {
                statement.execute("SET LOCAL app.card = '" + card + "'");
            }
            return question.answer(statement);
        } catch (SQLException e) {
            return e.getSQLState();
        } finally {
            if (!connection.isClosed()) {
                connection.rollback();
            }
        }
    }

    private static String text(ResultSet result) throws SQLException {
        StringJoiner rows = new StringJoiner(" / ").setEmptyValue("no rows");
        int columns = result.getMetaData().getColumnCount();
        while (result.next()) {
            StringJoiner row = new StringJoiner(",");
            for (int i = 1; i <= columns; i++) {
                row.add(String.valueOf(result.getString(i)));
            }
            rows.add(row.toString());
        }
        return rows.toString();
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }

    private interface Question {
        String answer(Statement statement) throws SQLException;
    }
}
