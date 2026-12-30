package com.calendarsync.integration.sports;

import com.calendarsync.event.SyncableEvent;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class SportsEventFactory {

    public SyncableEvent fromMatch(CatalogDefinition catalog, SportsMatch match) {
        String title = buildTitle(catalog, match);
        String description = buildDescription(catalog, match);
        Instant endAtUtc = match.startAtUtc().plus(Duration.ofMinutes(catalog.durationMinutes()));

        return new SyncableEvent(
                String.valueOf(match.matchNumber()),
                title,
                description,
                match.location(),
                match.startAtUtc(),
                endAtUtc,
                catalog.reminderMinutes()
        );
    }

    private String buildTitle(CatalogDefinition catalog, SportsMatch match) {
        String prefix = (catalog.season() != null && !catalog.season().isBlank())
                ? catalog.name() + " " + catalog.season()
                : catalog.name();

        if (match.homeScore() != null && match.awayScore() != null) {
            return String.format("%s: %s %d-%d %s",
                    prefix, match.homeTeam(), match.homeScore(), match.awayScore(), match.awayTeam());
        }
        return String.format("%s: %s vs %s", prefix, match.homeTeam(), match.awayTeam());
    }

    private String buildDescription(CatalogDefinition catalog, SportsMatch match) {
        if (catalog.hasPhaseLabels()) {
            String phase = catalog.phaseLabel(match.roundNumber());
            if (phase == null) {
                phase = "Ronda " + match.roundNumber();
            }
            String groupSuffix = (match.group() != null && !match.group().isBlank())
                    ? " - " + match.group()
                    : "";
            return String.format("Partido N° %d - %s%s", match.matchNumber(), phase, groupSuffix);
        }
        int roundOrMatch = match.roundNumber() != null ? match.roundNumber() : match.matchNumber();
        return catalog.roundLabel() + " " + roundOrMatch;
    }
}
