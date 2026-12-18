package com.venn.velocity.load.domain;

import java.util.Objects;

public sealed interface LoadDecision {

    default boolean isAccepted() {
        return this instanceof Accepted;
    }

    record Accepted() implements LoadDecision {
    }

    record Declined(DeclineReason reason) implements LoadDecision {

        public Declined {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
