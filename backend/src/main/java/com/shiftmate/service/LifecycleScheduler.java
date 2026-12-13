package com.shiftmate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs the background jobs every minute, each one in its own transaction. */
@Component
@ConditionalOnProperty(name = "app.scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class LifecycleScheduler {

    private static final Logger log = LoggerFactory.getLogger(LifecycleScheduler.class);

    private final LifecycleService lifecycle;

    public LifecycleScheduler(LifecycleService lifecycle) {
        this.lifecycle = lifecycle;
    }

    @Scheduled(initialDelay = 20_000, fixedDelay = 60_000)
    public void tick() {
        run("expire offers", lifecycle::expireOffers);
        run("reminders", lifecycle::sendReminders);
        run("start shifts", lifecycle::startShifts);
        run("no-shows", lifecycle::markNoShows);
        run("auto-complete", lifecycle::autoComplete);
    }

    private void run(String name, Runnable job) {
        try {
            job.run();
        } catch (Exception e) {
            log.warn("Background job '{}' failed: {}", name, e.getMessage(), e);
        }
    }
}
