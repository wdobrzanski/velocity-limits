package com.venn.velocity.load.infrastructure;

import com.venn.velocity.load.domain.CustomerActivity;
import com.venn.velocity.load.domain.LoadAttempt;
import com.venn.velocity.load.domain.LoadDecision;
import com.venn.velocity.load.domain.LoadDecision.Accepted;
import com.venn.velocity.load.domain.LoadDecision.Declined;
import com.venn.velocity.load.domain.LoadRepository;
import com.venn.velocity.load.domain.Money;
import com.venn.velocity.load.domain.TimeWindow;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcLoadRepository implements LoadRepository {

    private final JdbcClient jdbc;

    public JdbcLoadRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean exists(String customerId, String loadId) {
        return jdbc.sql("""
                        SELECT EXISTS (
                            SELECT 1 FROM load_attempt
                            WHERE customer_id = :customerId AND load_id = :loadId
                        )
                        """)
                .param("customerId", customerId)
                .param("loadId", loadId)
                .query(Boolean.class)
                .single();
    }

    @Override
    public CustomerActivity findAcceptedActivity(String customerId, TimeWindow day, TimeWindow week) {
        return jdbc.sql("""
                        SELECT
                            COUNT(*) FILTER (
                                WHERE attempted_at >= :dayStart AND attempted_at < :dayEnd) AS daily_count,
                            COALESCE(SUM(amount) FILTER (
                                WHERE attempted_at >= :dayStart AND attempted_at < :dayEnd), 0) AS daily_total,
                            COALESCE(SUM(amount), 0) AS weekly_total
                        FROM load_attempt
                        WHERE customer_id = :customerId
                          AND accepted
                          AND attempted_at >= :weekStart
                          AND attempted_at < :weekEnd
                        """)
                .param("customerId", customerId)
                .param("dayStart", utc(day.start()))
                .param("dayEnd", utc(day.end()))
                .param("weekStart", utc(week.start()))
                .param("weekEnd", utc(week.end()))
                .query((rs, _) -> new CustomerActivity(
                        rs.getInt("daily_count"),
                        new Money(rs.getBigDecimal("daily_total")),
                        new Money(rs.getBigDecimal("weekly_total"))))
                .single();
    }

    @Override
    public void save(LoadAttempt attempt, LoadDecision decision) {
        String declineReason = switch (decision) {
            case Accepted() -> null;
            case Declined(var reason) -> reason.name();
        };
        jdbc.sql("""
                        INSERT INTO load_attempt
                            (customer_id, load_id, amount, attempted_at, accepted, decline_reason)
                        VALUES
                            (:customerId, :loadId, :amount, :attemptedAt, :accepted, :declineReason)
                        """)
                .param("customerId", attempt.customerId())
                .param("loadId", attempt.loadId())
                .param("amount", attempt.amount().amount())
                .param("attemptedAt", utc(attempt.time()))
                .param("accepted", declineReason == null)
                .param("declineReason", declineReason)
                .update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
