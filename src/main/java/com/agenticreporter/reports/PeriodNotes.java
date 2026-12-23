package com.agenticreporter.reports;

import com.agenticreporter.identity.AccessScope;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Typical traps of a period: today is not over, the data begins later, two periods have different lengths. */
@Component
public class PeriodNotes {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final DataTime dataTime;

    PeriodNotes(DataTime dataTime) {
        this.dataTime = dataTime;
    }

    public List<String> of(Periods periods, AccessScope scope) {
        List<String> notes = new ArrayList<>(of(periods.main(), scope));
        if (periods.compared()) {
            of(periods.comparison(), scope).stream().filter(note -> !notes.contains(note)).forEach(notes::add);
            if (periods.main().days() != periods.comparison().days()) {
                notes.add("The two periods differ in length: %d and %d days".formatted(periods.main().days(), periods.comparison().days()));
            }
        }
        return notes;
    }

    public List<String> of(Period period, AccessScope scope) {
        List<String> notes = new ArrayList<>();
        LocalDate today = dataTime.today(scope.business());
        if (period.contains(today)) {
            notes.add("%s is today and not over; the data ends at %s".formatted(today, dataTime.dataUntil(scope.business()).format(TIME)));
        }
        if (period.to().isAfter(today)) {
            notes.add("The period ends in the future. Today is " + today);
        }
        if (period.from().isBefore(scope.firstVisibleDay())) {
            notes.add("The visible data begins on " + scope.firstVisibleDay());
        }
        return notes;
    }
}
