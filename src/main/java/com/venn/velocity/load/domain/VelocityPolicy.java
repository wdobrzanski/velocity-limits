package com.venn.velocity.load.domain;

import com.venn.velocity.load.domain.LoadDecision.Accepted;
import com.venn.velocity.load.domain.LoadDecision.Declined;

public class VelocityPolicy {

    private final VelocityLimits limits;

    public VelocityPolicy(VelocityLimits limits) {
        this.limits = limits;
    }

    public LoadDecision evaluate(Money amount, CustomerActivity activity) {
        if (activity.dailyCount() >= limits.dailyCount()) {
            return new Declined(DeclineReason.DAILY_COUNT_EXCEEDED);
        }
        if (activity.dailyTotal().plus(amount).isGreaterThan(limits.dailyAmount())) {
            return new Declined(DeclineReason.DAILY_AMOUNT_EXCEEDED);
        }
        if (activity.weeklyTotal().plus(amount).isGreaterThan(limits.weeklyAmount())) {
            return new Declined(DeclineReason.WEEKLY_AMOUNT_EXCEEDED);
        }
        return new Accepted();
    }
}
