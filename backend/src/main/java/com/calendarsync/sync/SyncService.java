package com.calendarsync.sync;

import com.calendarsync.integration.google.GoogleCalendarAdapter;
import com.calendarsync.integration.google.GoogleEventMapper;
import com.calendarsync.integration.google.GoogleTokenService;
import com.calendarsync.integration.sports.FixtureDefinition;
import com.calendarsync.integration.sports.SportsMatch;
import com.calendarsync.integration.sports.SportsProvider;
import com.calendarsync.user.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class SyncService {

    private final FixtureCatalog fixtureCatalog;
    private final SportsProvider sportsProvider;
    private final GoogleTokenService googleTokenService;
    private final GoogleEventMapper googleEventMapper;
    private final GoogleCalendarAdapter googleCalendarAdapter;
    private final long delayMs;

    public SyncService(
            FixtureCatalog fixtureCatalog,
            SportsProvider sportsProvider,
            GoogleTokenService googleTokenService,
            GoogleEventMapper googleEventMapper,
            GoogleCalendarAdapter googleCalendarAdapter,
            @Value("${app.sync.delay-ms:100}") long delayMs
    ) {
        this.fixtureCatalog = fixtureCatalog;
        this.sportsProvider = sportsProvider;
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

    public SyncReport syncFixture(User user, String fixtureKey, String calendarIdOverride) {
        FixtureDefinition fixture = fixtureCatalog.findByKey(fixtureKey)
                .orElseThrow(() -> new IllegalArgumentException("Fixture no encontrado: " + fixtureKey));

        String accessToken = googleTokenService.getFreshAccessToken(user);
        String targetCalendarId = (calendarIdOverride != null && !calendarIdOverride.isBlank())
                ? calendarIdOverride.trim()
                : fixture.defaultCalendarId();

        return runSync(accessToken, fixture, targetCalendarId);
    }

    public List<SyncReport> syncAll(User user, String calendarIdOverride) {
        String accessToken = googleTokenService.getFreshAccessToken(user);
        List<SyncReport> reports = new ArrayList<>();
        for (FixtureDefinition fixture : fixtureCatalog.findAll()) {
            String targetCalendarId = (calendarIdOverride != null && !calendarIdOverride.isBlank())
                    ? calendarIdOverride.trim()
                    : fixture.defaultCalendarId();
            reports.add(runSync(accessToken, fixture, targetCalendarId));
        }
        return reports;
    }

    private SyncReport runSync(String accessToken, FixtureDefinition fixture, String calendarId) {
        List<SportsMatch> matches = sportsProvider.fetchMatches(fixture);
        int created = 0;
        int updated = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();

        for (SportsMatch match : matches) {
            String eventId = googleEventMapper.buildGoogleEventId(fixture, match);
            Map<String, Object> body = googleEventMapper.toGoogleEventBody(fixture, match);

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
                fixture.key(),
                fixture.name(),
                calendarId,
                matches.size(),
                created,
                updated,
                failed,
                errors
        );
    }
}
