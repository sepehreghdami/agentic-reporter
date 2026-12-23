package com.agenticreporter.calendar;

import com.ibm.icu.util.Calendar;
import com.ibm.icu.util.GregorianCalendar;
import com.ibm.icu.util.PersianCalendar;
import com.ibm.icu.util.TimeZone;

import java.time.Duration;
import java.time.LocalDate;

/** The calendars that a business may use. The names are the values of the column {@code tenant.calendar}. */
public enum CalendarSystem {

    GREGORIAN {
        @Override
        Calendar newCalendar() {
            return new GregorianCalendar(TimeZone.GMT_ZONE);
        }
    },
    PERSIAN {
        @Override
        Calendar newCalendar() {
            return new PersianCalendar(TimeZone.GMT_ZONE);
        }
    };

    private static final long MILLIS_PER_DAY = Duration.ofDays(1).toMillis();

    /** ICU calendars are not thread-safe, so every call works with its own. */
    abstract Calendar newCalendar();

    /** The month of this calendar in which the day lies. */
    public CalendarMonth monthOf(LocalDate day) {
        Calendar calendar = newCalendar();
        calendar.setTimeInMillis(day.toEpochDay() * MILLIS_PER_DAY);
        LocalDate start = day.minusDays(calendar.get(Calendar.DAY_OF_MONTH) - 1L);
        int length = calendar.getActualMaximum(Calendar.DAY_OF_MONTH);
        return new CalendarMonth(calendar.get(Calendar.EXTENDED_YEAR), calendar.get(Calendar.MONTH) + 1, start, start.plusDays(length - 1L));
    }
}
