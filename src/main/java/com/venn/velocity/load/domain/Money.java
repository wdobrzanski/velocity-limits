package com.venn.velocity.load.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** A dollar amount, always with two decimals so that equal amounts are equal objects. */
public record Money(BigDecimal amount) {

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("amount must not be negative");
        }
        // Fails on fractions of a cent instead of rounding.
        amount = amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    public static Money of(String amount) {
        return new Money(new BigDecimal(amount));
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public boolean isGreaterThan(Money other) {
        return amount.compareTo(other.amount) > 0;
    }

    @Override
    public String toString() {
        return "$" + amount.toPlainString();
    }
}
