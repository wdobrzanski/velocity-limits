package com.venn.velocity.load.application;

import com.venn.velocity.load.domain.CustomerActivity;
import com.venn.velocity.load.domain.LoadAttempt;
import com.venn.velocity.load.domain.LoadDecision;
import com.venn.velocity.load.domain.LoadDecision.Accepted;
import com.venn.velocity.load.domain.LoadDecision.Declined;
import com.venn.velocity.load.domain.LoadRepository;
import com.venn.velocity.load.domain.TimeWindow;
import com.venn.velocity.load.domain.VelocityPolicy;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProcessLoadService {

    private static final Logger log = LoggerFactory.getLogger(ProcessLoadService.class);

    private final LoadRepository loads;
    private final VelocityPolicy policy;

    public ProcessLoadService(LoadRepository loads, VelocityPolicy policy) {
        this.loads = loads;
        this.policy = policy;
    }

    /**
     * Not safe to call concurrently for the same customer: both calls could read the same totals and
     * together exceed a limit.
     *
     * @return the decision, or empty if the customer has already used this load ID
     */
    @Transactional
    public Optional<LoadDecision> process(LoadAttempt attempt) {
        if (loads.exists(attempt.customerId(), attempt.loadId())) {
            log.info("Load ignored as duplicate: loadId={} customerId={}", attempt.loadId(), attempt.customerId());
            return Optional.empty();
        }

        CustomerActivity activity = loads.findAcceptedActivity(
                attempt.customerId(), TimeWindow.dayOf(attempt.time()), TimeWindow.weekOf(attempt.time())
        );
        LoadDecision decision = policy.evaluate(attempt.amount(), activity);
        loads.save(attempt, decision);

        logDecision(attempt, activity, decision);
        return Optional.of(decision);
    }

    private static void logDecision(LoadAttempt attempt, CustomerActivity activity, LoadDecision decision) {
        switch (decision) {
            case Accepted() -> log.debug("Load accepted: loadId={} customerId={} amount={} time={}",
                    attempt.loadId(), attempt.customerId(), attempt.amount(), attempt.time()
            );
            case Declined(var reason) -> log.info(
                    "Load declined: reason={} loadId={} customerId={} amount={} time={} "
                            + "dailyCount={} dailyTotal={} weeklyTotal={}",
                    reason, attempt.loadId(), attempt.customerId(), attempt.amount(), attempt.time(),
                    activity.dailyCount(), activity.dailyTotal(), activity.weeklyTotal()
            );
        }
    }
}
