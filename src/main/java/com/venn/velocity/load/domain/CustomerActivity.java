package com.venn.velocity.load.domain;

import java.util.Objects;

/** A customer's accepted loads in the current day and week. */
public record CustomerActivity(int dailyCount, Money dailyTotal, Money weeklyTotal) {

    public CustomerActivity {
        Objects.requireNonNull(dailyTotal, "dailyTotal");
        Objects.requireNonNull(weeklyTotal, "weeklyTotal");
        if (dailyCount < 0) {
            throw new IllegalArgumentException("dailyCount must not be negative");
        }
        if (dailyTotal.isGreaterThan(weeklyTotal)) {
            throw new IllegalArgumentException("dailyTotal must not exceed weeklyTotal");
        }
    }
}
