package com.venn.velocity.load.domain;

import static com.venn.velocity.load.domain.DeclineReason.DAILY_AMOUNT_EXCEEDED;
import static com.venn.velocity.load.domain.DeclineReason.DAILY_COUNT_EXCEEDED;
import static com.venn.velocity.load.domain.DeclineReason.WEEKLY_AMOUNT_EXCEEDED;
import static org.assertj.core.api.Assertions.assertThat;

import com.venn.velocity.load.domain.LoadDecision.Accepted;
import com.venn.velocity.load.domain.LoadDecision.Declined;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VelocityPolicyTest {

    private final VelocityPolicy policy =
            new VelocityPolicy(new VelocityLimits(Money.of("5000"), Money.of("20000"), 3));

    @ParameterizedTest(name = "{0} after {1} loads, {2} today, {3} this week")
    @CsvSource({
            "0.01,    0, 0,       0",
            "5000.00, 0, 0,       0",
            "2499.75, 1, 2500.25, 2500.25",
            "1.00,    2, 2.00,    2.00",
            "5000.00, 0, 0,       15000.00",
    })
    void acceptsUpToAndIncludingEachLimit(String amount, int count, String today, String week) {
        assertThat(evaluate(amount, count, today, week)).isEqualTo(new Accepted());
    }

    @ParameterizedTest(name = "{0} after {1} loads, {2} today")
    @CsvSource({
            "5000.01, 0, 0",
            "2499.76, 1, 2500.25",
            "3000.00, 1, 3000.00",
    })
    void declinesAboveDailyAmount(String amount, int count, String today) {
        assertThat(evaluate(amount, count, today, today)).isEqualTo(new Declined(DAILY_AMOUNT_EXCEEDED));
    }

    @ParameterizedTest(name = "{0} after {1} this week")
    @CsvSource({
            "5000.00, 15000.01",
            "0.01,    20000.00",
    })
    void declinesAboveWeeklyAmount(String amount, String week) {
        assertThat(evaluate(amount, 0, "0", week)).isEqualTo(new Declined(WEEKLY_AMOUNT_EXCEEDED));
    }

    @ParameterizedTest(name = "{0} today")
    @CsvSource({"3", "4"})
    void declinesFourthLoadOfTheDayRegardlessOfAmount(int count) {
        assertThat(evaluate("0.01", count, "3.00", "3.00")).isEqualTo(new Declined(DAILY_COUNT_EXCEEDED));
    }

    private LoadDecision evaluate(String amount, int count, String today, String week) {
        return policy.evaluate(
                Money.of(amount), new CustomerActivity(count, Money.of(today), Money.of(week)));
    }
}
