package com.agenticreporter.results;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Turns the values of a query into the few simple types of a stored result. */
public final class Cells {

    private Cells() {
    }

    public static List<List<Object>> plain(List<List<Object>> rows, ZoneId zone) {
        return rows.stream().map(row -> {
            List<Object> cells = new ArrayList<>(row.size());                // not List.of: a cell may be null
            row.forEach(value -> cells.add(plain(value, zone)));
            return cells;
        }).toList();
    }

    private static Object plain(Object value, ZoneId zone) {
        return switch (value) {
            case null -> null;
            case Boolean truth -> truth;
            case Number number -> plain(new BigDecimal(number.toString()));
            case OffsetDateTime time -> time.atZoneSameInstant(zone).toLocalDateTime().truncatedTo(ChronoUnit.MINUTES).toString().replace('T', ' ');
            default -> value.toString();
        };
    }

    /** 12.50 becomes 12.5 and 1E+3 becomes 1000. */
    public static BigDecimal plain(BigDecimal number) {
        BigDecimal stripped = number.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }
}
