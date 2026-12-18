package com.venn.velocity.load.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void addsExactly() {
        assertThat(Money.of("0.10").plus(Money.of("0.20"))).isEqualTo(Money.of("0.30"));
    }

    @Test
    void equalityIgnoresHowTheAmountWasWritten() {
        assertThat(Money.of("5000")).isEqualTo(Money.of("5000.00")).hasToString("$5000.00");
    }

    @Test
    void refusesToRoundFractionsOfACent() {
        assertThatThrownBy(() -> Money.of("0.001")).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void refusesNegativeAmounts() {
        assertThatThrownBy(() -> Money.of("-1")).isInstanceOf(IllegalArgumentException.class);
    }
}
