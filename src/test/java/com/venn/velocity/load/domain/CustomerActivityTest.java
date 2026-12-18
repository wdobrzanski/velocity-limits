package com.venn.velocity.load.domain;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class CustomerActivityTest {

    @Test
    void refusesMissingTotals() {
        assertThatNullPointerException().isThrownBy(() -> new CustomerActivity(0, null, Money.ZERO));
        assertThatNullPointerException().isThrownBy(() -> new CustomerActivity(0, Money.ZERO, null));
    }

    @Test
    void refusesNegativeCount() {
        assertThatIllegalArgumentException().isThrownBy(() -> new CustomerActivity(-1, Money.ZERO, Money.ZERO));
    }

    @Test
    void refusesDailyTotalAboveWeeklyTotal() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CustomerActivity(1, Money.of("10.01"), Money.of("10.00")));
    }
}
