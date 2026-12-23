package com.agenticreporter.reports;

import com.agenticreporter.calendar.ClockProperties;
import com.agenticreporter.identity.BusinessProfile;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;

/** What "today" is for a business, and up to which moment the data is complete. */
@Component
public class DataTime {

    private final Clock clock;
    private final ClockProperties properties;

    DataTime(Clock clock, ClockProperties properties) {
        this.clock = clock;
        this.properties = properties;
    }

    public ZonedDateTime now(BusinessProfile business) {
        return clock.instant().atZone(business.timeZone());
    }

    /** The working day. It changes at night, so at 01:30 "today" is still the day that began in the morning. */
    public LocalDate today(BusinessProfile business) {
        return business.dayAt(clock.instant());
    }

    /** With one database this is the current time. With a replica it would be the time of the last change that has arrived there. */
    public ZonedDateTime dataUntil(BusinessProfile business) {
        return properties.dataUntil() == null ? now(business) : properties.dataUntil().atZoneSameInstant(business.timeZone());
    }
}
