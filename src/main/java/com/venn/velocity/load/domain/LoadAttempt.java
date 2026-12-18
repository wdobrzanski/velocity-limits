package com.venn.velocity.load.domain;

import java.time.Instant;

/** {@code loadId} is unique per customer, not globally. */
public record LoadAttempt(String loadId, String customerId, Money amount, Instant time) {
}
