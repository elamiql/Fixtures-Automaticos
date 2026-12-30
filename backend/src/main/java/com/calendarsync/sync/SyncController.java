package com.calendarsync.sync;

import com.calendarsync.user.User;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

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

    @GetMapping(value = "/sync/{fixtureKey}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter syncOneStream(
            @AuthenticationPrincipal User user,
            @PathVariable String fixtureKey
    ) {
        SseEmitter emitter = new SseEmitter(180_000L);

        CompletableFuture.runAsync(() -> {
            try {
                SyncService.SyncReport report = syncService.syncFixtureWithProgress(user, fixtureKey, progress -> {
                    try {
                        emitter.send(SseEmitter.event().name("progress").data(progress));
                    } catch (IOException ignored) {
                        emitter.complete();
                    }
                });
                emitter.send(SseEmitter.event().name("complete").data(report));
                emitter.complete();
            } catch (Exception ex) {
                try {
                    String msg = ex.getMessage() != null ? ex.getMessage() : "Error al sincronizar el catálogo.";
                    emitter.send(SseEmitter.event().name("sync-error").data(Map.of("error", msg)));
                } catch (IOException ignored) {
                    // Cliente desconectado
                }
                emitter.complete();
            }
        });

        return emitter;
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
