package com.calendarsync.integration.google;

import com.calendarsync.integration.sports.CatalogDefinition;
import com.calendarsync.integration.sports.SportsMatch;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GoogleEventMapperTest {

    private final GoogleEventMapper mapper = new GoogleEventMapper();

    @Test
    void padsShortPrefixesToMeetGoogleMinLengthFive() {
        CatalogDefinition ucl = new CatalogDefinition(
                "ucl-barca", "Champions League", "2026", "FOOTBALL",
                "fixturedownload", "ucl", "primary",
                Map.of("url", "https://example.com")
        );
        SportsMatch match = new SportsMatch(
                1, 1, null, "FC Barcelona", "Bayern Munich", null, null, "Camp Nou",
                Instant.parse("2026-09-15T19:00:00Z")
        );

        String eventId = mapper.buildGoogleEventId(ucl, match);

        assertThat(eventId).isEqualTo("ucl001");
        assertThat(eventId.length()).isGreaterThanOrEqualTo(5);
    }

    @Test
    void preservesLongPrefixesAndFormatsScoreAndWorldCupPhase() {
        CatalogDefinition mundial = new CatalogDefinition(
                "mundial-2026", "Mundial", "2026", "FOOTBALL",
                "fixturedownload", "mundial2026match", "primary",
                Map.of("url", "https://example.com", "worldCupPhases", "true")
        );
        SportsMatch match = new SportsMatch(
                104, 8, null, "Argentina", "France", 2, 1, "MetLife Stadium",
                Instant.parse("2026-07-19T19:00:00Z")
        );

        Map<String, Object> body = mapper.toGoogleEventBody(mundial, match);

        assertThat(body.get("id")).isEqualTo("mundial2026match104");
        assertThat(body.get("summary")).isEqualTo("Mundial 2026: Argentina 2-1 France");
        assertThat(body.get("description")).isEqualTo("Partido N° 104 - Final");
        assertThat(body.get("location")).isEqualTo("MetLife Stadium");
    }
}
