package com.routealert.service;

import com.routealert.dao.EventDAO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background scheduler that automatically transitions past-due APPROVED events to EXPIRED
 * so resolved or expired disruptions no longer appear as active on the Live Map.
 */
@Component
public class EventExpirationScheduler {

    private static final Logger log = LoggerFactory.getLogger(EventExpirationScheduler.class);

    private final EventDAO eventDAO;

    public EventExpirationScheduler(EventDAO eventDAO) {
        this.eventDAO = eventDAO;
    }

    @Scheduled(fixedRateString = "${routealert.scheduler.expiration-rate-ms:60000}")
    public void expirePastEvents() {
        try {
            int updated = eventDAO.markExpiredEvents();
            if (updated > 0) {
                log.info("Expired {} past-due road disruption event(s).", updated);
            }
        } catch (Exception ex) {
            log.warn("Scheduled event expiration check failed: {}", ex.getMessage());
        }
    }
}
