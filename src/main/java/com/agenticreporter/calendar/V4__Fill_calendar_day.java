package com.agenticreporter.calendar;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;

/** Flyway migration 4: the month of every day from 2015 to 2040 in every calendar. The views join this table. */
@Component
class V4__Fill_calendar_day extends BaseJavaMigration {

    private static final LocalDate FIRST = LocalDate.of(2015, 1, 1);
    private static final LocalDate LAST = LocalDate.of(2040, 12, 31);

    @Override
    public void migrate(Context context) throws SQLException {
        String sql = "INSERT INTO calendar_day (calendar, on_day, month_start, month_label) VALUES (?, ?, ?, ?)";
        try (PreparedStatement insert = context.getConnection().prepareStatement(sql)) {
            for (CalendarSystem calendar : CalendarSystem.values()) {
                for (LocalDate day = FIRST; !day.isAfter(LAST); day = day.plusDays(1)) {
                    CalendarMonth month = calendar.monthOf(day);
                    insert.setString(1, calendar.name());
                    insert.setObject(2, day);
                    insert.setObject(3, month.start());
                    insert.setString(4, month.label());
                    insert.addBatch();
                }
                insert.executeBatch();
            }
        }
    }
}
