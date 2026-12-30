package com.calendarsync.scheduler;

import com.calendarsync.sync.SyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class SportsSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(SportsSyncScheduler.class);

    private final SyncService syncService;

    public SportsSyncScheduler(SyncService syncService) {
        this.syncService = syncService;
    }

    @Scheduled(cron = "${app.scheduler.sports-cron:0 0 4 */3 * *}", zone = "UTC")
    public void syncOfficialCatalogs() {
        log.info("Iniciando actualización programada de catálogos oficiales...");
        int count = syncService.refreshAllOfficialCatalogsInDatabase();
        log.info("Actualización programada completada: {} catálogos refrescados en BD.", count);
    }
}
