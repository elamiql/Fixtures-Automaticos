package com.calendarsync.integration.sports;

import com.calendarsync.event.SyncableEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SportsEventFactoryTest {

    private final SportsEventFactory factory = new SportsEventFactory();

    @Test
    void buildsWorldCupEventUsingConfiguredPhaseLabelsAndDuration() {
        CatalogDefinition mundial = new CatalogDefinition(
                "mundial-2026", "Mundial", null, "FIFA World Cup 2026", "2026", "FOOTBALL",
                "fixturedownload", "mundial2026match", "primary",
                Map.of("durationMinutes", "180", "reminderMinutes", "45"),
                Map.of("8", "Final")
        );
        SportsMatch match = new SportsMatch(
                104, 8, null, "Argentina", "France", 2, 1, "MetLife Stadium",
                Instant.parse("2026-07-19T19:00:00Z")
        );

        SyncableEvent event = factory.fromMatch(mundial, match);

        assertThat(event.externalId()).isEqualTo("104");
        assertThat(event.title()).isEqualTo("Mundial 2026: Argentina 2-1 France");
        assertThat(event.description()).isEqualTo("Partido N° 104 - Final");
        assertThat(event.location()).isEqualTo("MetLife Stadium");
        assertThat(event.endAtUtc()).isEqualTo(Instant.parse("2026-07-19T22:00:00Z"));
        assertThat(event.reminderMinutes()).isEqualTo(45);
    }

    @Test
    void usesDefaultDurationAndCustomRoundLabelWhenNoPhaseLabels() {
        CatalogDefinition league = new CatalogDefinition(
                "f1-2026", "Fórmula 1", null, null, "2026", "MOTORSPORT",
                "custom", "f1race", "primary",
                Map.of("roundLabel", "Gran Premio N°"),
                Map.of()
        );
        SportsMatch match = new SportsMatch(
                5, 5, null, "GP de Mónaco", "Carrera", null, null, "Circuito de Mónaco",
                Instant.parse("2026-05-24T13:00:00Z")
        );

        SyncableEvent event = factory.fromMatch(league, match);

        assertThat(event.title()).isEqualTo("Fórmula 1 2026: GP de Mónaco vs Carrera");
        assertThat(event.description()).isEqualTo("Gran Premio N° 5");
        assertThat(event.endAtUtc()).isEqualTo(Instant.parse("2026-05-24T15:30:00Z"));
        assertThat(event.reminderMinutes()).isEqualTo(30);
    }
}
