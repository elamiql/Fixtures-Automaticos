package com.calendarsync.sync;

import com.calendarsync.integration.google.GoogleCalendarAdapter;
import com.calendarsync.integration.google.GoogleEventMapper;
import com.calendarsync.integration.google.GoogleTokenService;
import com.calendarsync.integration.sports.AbstractSportsProvider;
import com.calendarsync.integration.sports.CatalogDefinition;
import com.calendarsync.integration.sports.SportsMatch;
import com.calendarsync.integration.sports.SportsProviderRegistry;
import com.calendarsync.user.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class SyncService {

    private final CatalogLoader catalogLoader;
    private final SportsProviderRegistry providerRegistry;
    private final GoogleTokenService googleTokenService;
    private final GoogleEventMapper googleEventMapper;
    private final GoogleCalendarAdapter googleCalendarAdapter;
    private final long delayMs;

    public SyncService(
            CatalogLoader catalogLoader,
            SportsProviderRegistry providerRegistry,
            GoogleTokenService googleTokenService,
            GoogleEventMapper googleEventMapper,
            GoogleCalendarAdapter googleCalendarAdapter,
            @Value("${app.sync.delay-ms:100}") long delayMs
    ) {
        this.catalogLoader = catalogLoader;
        this.providerRegistry = providerRegistry;
        this.googleTokenService = googleTokenService;
        this.googleEventMapper = googleEventMapper;
        this.googleCalendarAdapter = googleCalendarAdapter;
        this.delayMs = delayMs;
    }

    public record SyncReport(
            String fixtureKey,
            String fixtureName,
            String calendarId,
            int totalMatches,
            int created,
            int updated,
            int failed,
            List<String> errors
    ) {}

    public SyncReport syncFixture(User user, String catalogKey, String calendarIdOverride) {
        CatalogDefinition catalog = catalogLoader.findByKey(catalogKey)
                .orElseThrow(() -> new IllegalArgumentException("Catálogo no encontrado: " + catalogKey));

        String accessToken = googleTokenService.getFreshAccessToken(user);
        String targetCalendarId = resolveCalendarId(catalog, calendarIdOverride);

        return runSync(accessToken, catalog, targetCalendarId);
    }

    public List<SyncReport> syncAll(User user, String calendarIdOverride) {
        String accessToken = googleTokenService.getFreshAccessToken(user);
        List<SyncReport> reports = new ArrayList<>();
        for (CatalogDefinition catalog : catalogLoader.findAll()) {
            String targetCalendarId = resolveCalendarId(catalog, calendarIdOverride);
            reports.add(runSync(accessToken, catalog, targetCalendarId));
        }
        return reports;
    }

    private String resolveCalendarId(CatalogDefinition catalog, String calendarIdOverride) {
        if (calendarIdOverride != null && !calendarIdOverride.isBlank()) {
            return calendarIdOverride.trim();
        }
        return catalog.defaultCalendarId();
    }

    private SyncReport runSync(String accessToken, CatalogDefinition catalog, String calendarId) {
        AbstractSportsProvider provider = providerRegistry.getProvider(catalog.provider());
        List<SportsMatch> matches = provider.fetchMatches(catalog);
        int created = 0;
        int updated = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();

        for (SportsMatch match : matches) {
            String eventId = googleEventMapper.buildGoogleEventId(catalog, match);
            Map<String, Object> body = googleEventMapper.toGoogleEventBody(catalog, match);

            try {
                GoogleCalendarAdapter.UpsertResult result =
                        googleCalendarAdapter.upsertEvent(accessToken, calendarId, eventId, body);
                if (result == GoogleCalendarAdapter.UpsertResult.CREATED) {
                    created++;
                } else {
                    updated++;
                }
            } catch (Exception e) {
                failed++;
                errors.add(String.format("Partido #%d (%s vs %s): %s",
                        match.matchNumber(), match.homeTeam(), match.awayTeam(), e.getMessage()));
            }

            if (delayMs > 0) {
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        return new SyncReport(
                catalog.key(),
                catalog.name(),
                calendarId,
                matches.size(),
                created,
                updated,
                failed,
                errors
        );
    }
}
