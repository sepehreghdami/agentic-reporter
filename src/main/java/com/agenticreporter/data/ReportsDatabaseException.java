package com.agenticreporter.data;

import java.sql.SQLException;

/** A query for a report did not give a result. */
public class ReportsDatabaseException extends RuntimeException {

    public enum Reason {
        /** The query took longer than allowed. */
        TIMEOUT,
        /** The query or its result needs too much memory or space. */
        TOO_LARGE,
        /** PostgreSQL does not accept the query. */
        REJECTED,
        /** The database does not answer, or it has no free connection. */
        UNAVAILABLE
    }

    private static final String STOPPED = "57014", OUT_OF_MEMORY = "53200", LIMIT_EXCEEDED = "53400", CONNECTION_FAILURE = "08006";

    private final Reason reason;

    private ReportsDatabaseException(Reason reason, SQLException cause) {
        super(cause.getMessage(), cause);
        this.reason = reason;
    }

    static ReportsDatabaseException of(SQLException e) {
        return new ReportsDatabaseException(reasonOf(e), e);
    }

    public Reason reason() {
        return reason;
    }

    private static Reason reasonOf(SQLException e) {
        String state = e.getSQLState() == null ? CONNECTION_FAILURE : e.getSQLState();       // the pool gives no state if no connection is free
        if (state.equals(STOPPED)) {
            return Reason.TIMEOUT;
        }
        if (state.equals(OUT_OF_MEMORY) || state.equals(LIMIT_EXCEEDED) || String.valueOf(e.getMessage()).contains("maxResultBuffer")) {
            return Reason.TOO_LARGE;
        }
        boolean serverAway = state.startsWith("08") || state.startsWith("53") || state.startsWith("57P") || state.startsWith("28");
        return serverAway ? Reason.UNAVAILABLE : Reason.REJECTED;
    }
}
