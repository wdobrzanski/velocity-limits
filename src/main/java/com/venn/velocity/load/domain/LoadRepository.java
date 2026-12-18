package com.venn.velocity.load.domain;

public interface LoadRepository {

    boolean exists(String customerId, String loadId);

    /** {@code day} must lie within {@code week}. */
    CustomerActivity findAcceptedActivity(String customerId, TimeWindow day, TimeWindow week);

    void save(LoadAttempt attempt, LoadDecision decision);
}
