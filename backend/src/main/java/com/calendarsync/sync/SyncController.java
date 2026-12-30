package com.calendarsync.sync;

import com.calendarsync.user.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SyncController {

    private final SyncService syncService;

    public SyncController(SyncService syncService) {
        this.syncService = syncService;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/fixtures")
    public List<SyncService.CatalogStatus> listFixtures(@AuthenticationPrincipal User user) {
        return syncService.listCatalogsForUser(user);
    }

    @PostMapping("/sync/{fixtureKey}")
    public SyncService.SyncReport syncOne(
            @AuthenticationPrincipal User user,
            @PathVariable String fixtureKey
    ) {
        return syncService.syncFixture(user, fixtureKey);
    }

    @PostMapping("/sync/all")
    public List<SyncService.SyncReport> syncAll(@AuthenticationPrincipal User user) {
        return syncService.syncAll(user);
    }

    @DeleteMapping("/sync/{fixtureKey}")
    public SyncService.DeleteCalendarReport deleteCalendar(
            @AuthenticationPrincipal User user,
            @PathVariable String fixtureKey
    ) {
        return syncService.deleteSyncedCalendar(user, fixtureKey);
    }
}
