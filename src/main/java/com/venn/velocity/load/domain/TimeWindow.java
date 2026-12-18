package com.venn.velocity.load.domain;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;

/** A period in UTC, from {@code start} inclusive to {@code end} exclusive. */
public record TimeWindow(Instant start, Instant end) {

    public static TimeWindow dayOf(Instant time) {
        LocalDate day = utcDate(time);
        return between(day, day.plusDays(1));
    }

    public static TimeWindow weekOf(Instant time) {
        LocalDate monday = utcDate(time).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return between(monday, monday.plusWeeks(1));
    }

    private static LocalDate utcDate(Instant time) {
        return LocalDate.ofInstant(time, ZoneOffset.UTC);
    }

    private static TimeWindow between(LocalDate start, LocalDate end) {
        return new TimeWindow(
                start.atStartOfDay(ZoneOffset.UTC).toInstant(),
                end.atStartOfDay(ZoneOffset.UTC).toInstant()
        );
    }
}
