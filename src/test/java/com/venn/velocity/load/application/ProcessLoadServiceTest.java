package com.venn.velocity.load.application;

import static com.venn.velocity.load.domain.DeclineReason.DAILY_AMOUNT_EXCEEDED;
import static com.venn.velocity.load.domain.DeclineReason.DAILY_COUNT_EXCEEDED;
import static com.venn.velocity.load.domain.DeclineReason.WEEKLY_AMOUNT_EXCEEDED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.venn.velocity.load.domain.DeclineReason;
import com.venn.velocity.load.domain.LoadAttempt;
import com.venn.velocity.load.domain.LoadDecision;
import com.venn.velocity.load.domain.LoadDecision.Accepted;
import com.venn.velocity.load.domain.LoadDecision.Declined;
import com.venn.velocity.load.domain.LoadRepository;
import com.venn.velocity.load.domain.Money;
import com.venn.velocity.load.infrastructure.JdbcLoadRepository;
import com.venn.velocity.load.infrastructure.VelocityConfiguration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;

/** Uses the real schema, SQL and configured limits. 2018-01-01 is a Monday. */
@JdbcTest
@Import({ProcessLoadService.class, JdbcLoadRepository.class, VelocityConfiguration.class})
class ProcessLoadServiceTest {

    private static final Optional<LoadDecision> ACCEPTED = Optional.of(new Accepted());
    private static final Optional<LoadDecision> IGNORED = Optional.empty();

    @Autowired
    private ProcessLoadService service;

    @Autowired
    private LoadRepository loads;

    private int nextId = 1;

    @Test
    void declinesSecondLoadOf3000InOneDay() {
        assertThat(load("3000", "2018-01-01T10:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("3000", "2018-01-01T11:00:00Z")).isEqualTo(declined(DAILY_AMOUNT_EXCEEDED));
    }

    @Test
    void declinesFourthLoadOf400InOneDay() {
        assertThat(load("400", "2018-01-01T10:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("400", "2018-01-01T11:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("400", "2018-01-01T12:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("400", "2018-01-01T13:00:00Z")).isEqualTo(declined(DAILY_COUNT_EXCEEDED));
    }

    @Test
    void declinedLoadsUseUpNeitherAmountNorCount() {
        for (int i = 0; i < 3; i++) {
            assertThat(load("5000.01", "2018-01-01T10:00:00Z")).isEqualTo(declined(DAILY_AMOUNT_EXCEEDED));
        }

        assertThat(load("5000", "2018-01-01T11:00:00Z")).isEqualTo(ACCEPTED);
    }

    @Test
    void dailyLimitsResetAtMidnightUtc() {
        assertThat(load("5000", "2018-01-01T23:59:59.999999999Z")).isEqualTo(ACCEPTED);
        assertThat(load("5000", "2018-01-02T00:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("0.01", "2018-01-02T23:59:59Z")).isEqualTo(declined(DAILY_AMOUNT_EXCEEDED));
    }

    @Test
    void weeklyLimitLastsThroughSundayAndResetsOnMonday() {
        for (int day = 1; day <= 4; day++) {
            assertThat(load("5000", "2018-01-0" + day + "T12:00:00Z")).isEqualTo(ACCEPTED);
        }

        assertThat(load("0.01", "2018-01-07T23:59:59Z")).isEqualTo(declined(WEEKLY_AMOUNT_EXCEEDED));
        assertThat(load("5000", "2018-01-08T00:00:00Z")).isEqualTo(ACCEPTED);
    }

    @Test
    void weeklyLimitSpansNewYear() {
        // Monday 2019-12-30 to Thursday 2020-01-02
        assertThat(load("5000", "2019-12-30T12:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("5000", "2019-12-31T12:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("5000", "2020-01-01T12:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("5000", "2020-01-02T12:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("0.01", "2020-01-03T12:00:00Z")).isEqualTo(declined(WEEKLY_AMOUNT_EXCEEDED));
    }

    @Test
    void limitsAreSeparateForEachCustomer() {
        assertThat(load("a", "customer-1", "5000", "2018-01-01T10:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("b", "customer-2", "5000", "2018-01-01T10:00:00Z")).isEqualTo(ACCEPTED);
    }

    @Test
    void ignoresRepeatOfAcceptedLoad() {
        assertThat(load("a", "customer-1", "3000", "2018-01-01T10:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("a", "customer-1", "1000", "2018-01-01T11:00:00Z")).isEqualTo(IGNORED);
        assertThat(load("b", "customer-1", "2000", "2018-01-01T12:00:00Z")).isEqualTo(ACCEPTED);
    }

    @Test
    void ignoresRepeatOfDeclinedLoadEvenIfItWouldNowBeAccepted() {
        assertThat(load("a", "customer-1", "5000.01", "2018-01-01T10:00:00Z"))
                .isEqualTo(declined(DAILY_AMOUNT_EXCEEDED));
        assertThat(load("a", "customer-1", "100", "2018-02-01T10:00:00Z")).isEqualTo(IGNORED);
    }

    @Test
    void sameLoadIdFromAnotherCustomerIsNotARepeat() {
        assertThat(load("a", "customer-1", "100", "2018-01-01T10:00:00Z")).isEqualTo(ACCEPTED);
        assertThat(load("a", "customer-2", "100", "2018-01-01T10:00:00Z")).isEqualTo(ACCEPTED);
    }

    @Test
    void databaseRefusesTheSameLoadTwice() {
        var attempt = new LoadAttempt("a", "customer-1", Money.of("1"), Instant.parse("2018-01-01T10:00:00Z"));
        loads.save(attempt, new Accepted());

        assertThatThrownBy(() -> loads.save(attempt, new Accepted())).isInstanceOf(DuplicateKeyException.class);
    }

    private Optional<LoadDecision> load(String amount, String time) {
        return load("load-" + nextId++, "customer-1", amount, time);
    }

    private Optional<LoadDecision> load(String loadId, String customerId, String amount, String time) {
        return service.process(new LoadAttempt(loadId, customerId, Money.of(amount), Instant.parse(time)));
    }

    private static Optional<LoadDecision> declined(DeclineReason reason) {
        return Optional.of(new Declined(reason));
    }
}
