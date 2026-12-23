package com.calendarsync.integration.google;

import com.calendarsync.integration.sports.FixtureDefinition;
import com.calendarsync.integration.sports.SportsMatch;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class GoogleEventMapper {

    private static final Duration MATCH_DURATION = Duration.ofHours(2).plusMinutes(30);

    private static final Map<Integer, String> WORLD_CUP_PHASES = Map.of(
            1, "Fase de Grupos - Jornada 1",
            2, "Fase de Grupos - Jornada 2",
            3, "Fase de Grupos - Jornada 3",
            4, "Octavos de Final",
            5, "Cuartos de Final",
            6, "Semifinales",
            7, "Tercer Lugar",
            8, "Final"
    );

    public String buildGoogleEventId(FixtureDefinition fixture, SportsMatch match) {
        String rawId = (fixture.eventIdPrefix() + match.matchNumber()).toLowerCase();
        // Google Calendar exige entre 5 y 1024 caracteres base32hex (a-v, 0-9).
        if (rawId.length() < 5) {
            rawId = fixture.eventIdPrefix().toLowerCase() + String.format("%03d", match.matchNumber());
        }
        return rawId;
    }

    public Map<String, Object> toGoogleEventBody(FixtureDefinition fixture, SportsMatch match) {
        String eventId = buildGoogleEventId(fixture, match);
        String summary = buildSummary(fixture, match);
        String description = buildDescription(fixture, match);
        Instant endAt = match.startAtUtc().plus(MATCH_DURATION);

        return Map.of(
                "id", eventId,
                "summary", summary,
                "location", match.location(),
                "description", description,
                "start", Map.of("dateTime", match.startAtUtc().toString(), "timeZone", "UTC"),
                "end", Map.of("dateTime", endAt.toString(), "timeZone", "UTC"),
                "reminders", Map.of(
                        "useDefault", false,
                        "overrides", List.of(Map.of("method", "popup", "minutes", 30))
                )
        );
    }

    private String buildSummary(FixtureDefinition fixture, SportsMatch match) {
        String prefix = fixture.name() + " " + fixture.seasonLabel();
        if (match.homeScore() != null && match.awayScore() != null) {
            return String.format("%s: %s %d-%d %s",
                    prefix, match.homeTeam(), match.homeScore(), match.awayScore(), match.awayTeam());
        }
        return String.format("%s: %s vs %s", prefix, match.homeTeam(), match.awayTeam());
    }

    private String buildDescription(FixtureDefinition fixture, SportsMatch match) {
        if (fixture.worldCupPhases()) {
            String phase = WORLD_CUP_PHASES.getOrDefault(match.roundNumber(), "Ronda " + match.roundNumber());
            String groupSuffix = (match.group() != null && !match.group().isBlank()) ? " - " + match.group() : "";
            return String.format("Partido N° %d - %s%s", match.matchNumber(), phase, groupSuffix);
        }
        return "Jornada N° " + (match.roundNumber() != null ? match.roundNumber() : match.matchNumber());
    }
}
