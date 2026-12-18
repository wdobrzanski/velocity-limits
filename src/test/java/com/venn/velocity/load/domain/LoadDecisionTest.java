package com.venn.velocity.load.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.venn.velocity.load.domain.LoadDecision.Accepted;
import com.venn.velocity.load.domain.LoadDecision.Declined;
import org.junit.jupiter.api.Test;

class LoadDecisionTest {

    @Test
    void onlyAcceptedIsAccepted() {
        assertThat(new Accepted().isAccepted()).isTrue();
        assertThat(new Declined(DeclineReason.DAILY_COUNT_EXCEEDED).isAccepted()).isFalse();
    }

    @Test
    void declineRequiresReason() {
        assertThatNullPointerException().isThrownBy(() -> new Declined(null));
    }
}
