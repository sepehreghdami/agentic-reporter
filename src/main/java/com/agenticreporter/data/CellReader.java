package com.agenticreporter.data;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Reads a value of a result as one of a few simple types: number, text, date, point in time, true or false. */
final class CellReader {

    private CellReader() {
    }

    static Object read(ResultSet result, int column) throws SQLException {
        Object value = result.getObject(column);
        return switch (value) {
            case null -> null;
            case Integer number -> number.longValue();
            case Long number -> number;
            case BigDecimal number -> number;
            case Double number -> number.isNaN() || number.isInfinite() ? null : BigDecimal.valueOf(number);
            case Float number -> number.isNaN() || number.isInfinite() ? null : new BigDecimal(number.toString());
            case Boolean truth -> truth;
            case Date ignored -> result.getObject(column, LocalDate.class);
            case Timestamp time -> result.getMetaData().getColumnTypeName(column).equals("timestamptz")
                    ? result.getObject(column, OffsetDateTime.class)
                    : time.toLocalDateTime();
            default -> value.toString();
        };
    }
}
