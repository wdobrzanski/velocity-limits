package com.venn.velocity.load.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TimeWindowTest {

    @ParameterizedTest
    @CsvSource({
            "2018-01-01T00:00:00Z,           2018-01-01T00:00:00Z, 2018-01-02T00:00:00Z",
            "2018-01-01T23:59:59.999999999Z, 2018-01-01T00:00:00Z, 2018-01-02T00:00:00Z",
            "2020-02-29T12:00:00Z,           2020-02-29T00:00:00Z, 2020-03-01T00:00:00Z",
            "2018-01-02T01:00:00+02:00,      2018-01-01T00:00:00Z, 2018-01-02T00:00:00Z",
    })
    void dayRunsFromMidnightToMidnightUtc(Instant time, Instant start, Instant end) {
        assertThat(TimeWindow.dayOf(time)).isEqualTo(new TimeWindow(start, end));
    }

    @ParameterizedTest
    @CsvSource({
            "2018-01-01T00:00:00Z, 2018-01-01T00:00:00Z, 2018-01-08T00:00:00Z", // Monday
            "2018-01-07T23:59:59Z, 2018-01-01T00:00:00Z, 2018-01-08T00:00:00Z", // Sunday
            "2018-01-08T00:00:00Z, 2018-01-08T00:00:00Z, 2018-01-15T00:00:00Z", // next Monday
            "2020-01-01T12:00:00Z, 2019-12-30T00:00:00Z, 2020-01-06T00:00:00Z", // across New Year
    })
    void weekRunsFromMondayToMondayUtc(Instant time, Instant start, Instant end) {
        assertThat(TimeWindow.weekOf(time)).isEqualTo(new TimeWindow(start, end));
    }
}
