package com.agenticreporter.calendar;

import com.ibm.icu.text.DateFormatSymbols;
import com.ibm.icu.text.SimpleDateFormat;
import com.ibm.icu.util.Calendar;
import com.ibm.icu.util.GregorianCalendar;
import com.ibm.icu.util.PersianCalendar;
import com.ibm.icu.util.TimeZone;
import com.ibm.icu.util.ULocale;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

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

    /** @return empty if this calendar has no such day, for example 31 Azar */
    public Optional<LocalDate> dayOf(int year, int month, int dayOfMonth) {
        Calendar calendar = newCalendar();
        calendar.setLenient(false);
        calendar.clear();
        calendar.set(Calendar.EXTENDED_YEAR, year);
        calendar.set(Calendar.MONTH, month - 1);
        calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
        try {
            return Optional.of(LocalDate.ofEpochDay(Math.floorDiv(calendar.getTimeInMillis(), MILLIS_PER_DAY)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Writes a day in this calendar, for example "30 Azar 1405" for the pattern "d MMMM yyyy". */
    public String format(LocalDate day, String pattern, Locale language) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, ULocale.forLocale(language));
        format.setCalendar(newCalendar());
        format.setDateFormatSymbols(new DateFormatSymbols(newCalendar(), ULocale.forLocale(language)));
        return format.format(new Date(day.toEpochDay() * MILLIS_PER_DAY));
    }

    /** The names of the twelve months in a language. */
    public List<String> monthNames(Locale language) {
        return List.of(new DateFormatSymbols(newCalendar(), ULocale.forLocale(language)).getMonths()).subList(0, 12);
    }

    /** The month of this calendar in which the day lies. */
    public CalendarMonth monthOf(LocalDate day) {
        Calendar calendar = newCalendar();
        calendar.setTimeInMillis(day.toEpochDay() * MILLIS_PER_DAY);
        LocalDate start = day.minusDays(calendar.get(Calendar.DAY_OF_MONTH) - 1L);
        int length = calendar.getActualMaximum(Calendar.DAY_OF_MONTH);
        return new CalendarMonth(calendar.get(Calendar.EXTENDED_YEAR), calendar.get(Calendar.MONTH) + 1, start, start.plusDays(length - 1L));
    }
}
