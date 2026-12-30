package com.calendarsync.scheduler;

import com.calendarsync.sync.SyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class GoogleSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(GoogleSyncScheduler.class);

    private final SyncService syncService;

    public GoogleSyncScheduler(SyncService syncService) {
        this.syncService = syncService;
    }

    @Scheduled(cron = "${app.scheduler.google-cron:0 15 4 */3 * *}", zone = "UTC")
    public void propagateChangesToSubscribers() {
        log.info("Iniciando propagación programada hacia Google Calendar...");
        syncService.propagateAllActiveSubscriptions();
        log.info("Propagación programada hacia Google Calendar finalizada.");
    }
}
