package com.venn.velocity.load.domain;

import java.util.Objects;

public record VelocityLimits(Money dailyAmount, Money weeklyAmount, int dailyCount) {

    public VelocityLimits {
        Objects.requireNonNull(dailyAmount, "dailyAmount");
        Objects.requireNonNull(weeklyAmount, "weeklyAmount");
        if (dailyCount < 1) {
            throw new IllegalArgumentException("dailyCount must be at least 1");
        }
    }
}
