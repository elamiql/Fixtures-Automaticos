package com.calendarsync.sync;

import com.calendarsync.integration.sports.CatalogDefinition;
import com.calendarsync.user.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SyncController {

    private final CatalogLoader catalogLoader;
    private final SyncService syncService;

    public SyncController(CatalogLoader catalogLoader, SyncService syncService) {
        this.catalogLoader = catalogLoader;
        this.syncService = syncService;
    }

    public record FixtureSummary(
            String key,
            String name,
            String seasonLabel,
            String category,
            String provider,
            String defaultCalendarId
    ) {}

    public record SyncRequest(String calendarId) {}

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/fixtures")
    public List<FixtureSummary> listFixtures() {
        return catalogLoader.findAll().stream()
                .map(this::toSummary)
                .toList();
    }

    @PostMapping("/sync/{fixtureKey}")
    public SyncService.SyncReport syncOne(
            @AuthenticationPrincipal User user,
            @PathVariable String fixtureKey,
            @RequestBody(required = false) SyncRequest request
    ) {
        String calendarId = request != null ? request.calendarId() : null;
        return syncService.syncFixture(user, fixtureKey, calendarId);
    }

    @PostMapping("/sync/all")
    public List<SyncService.SyncReport> syncAll(
            @AuthenticationPrincipal User user,
            @RequestBody(required = false) SyncRequest request
    ) {
        String calendarId = request != null ? request.calendarId() : null;
        return syncService.syncAll(user, calendarId);
    }

    private FixtureSummary toSummary(CatalogDefinition c) {
        return new FixtureSummary(
                c.key(),
                c.name(),
                c.season(),
                c.category(),
                c.provider(),
                c.defaultCalendarId()
        );
    }
}
