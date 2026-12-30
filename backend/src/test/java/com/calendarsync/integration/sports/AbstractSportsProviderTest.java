package com.calendarsync.integration.sports;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AbstractSportsProviderTest {

    private static class FakeProvider extends AbstractSportsProvider {
        private final List<SportsMatch> raw;

        FakeProvider(List<SportsMatch> raw) {
            this.raw = raw;
        }

        @Override
        public String providerKey() {
            return "fake";
        }

        @Override
        protected List<SportsMatch> fetchRawMatches(CatalogDefinition catalog) {
            return raw;
        }
    }

    @Test
    void normalizesTeamsLocationAndFiltersMatchesWithoutDate() {
        CatalogDefinition catalog = new CatalogDefinition(
                "test", "Test League", null, null, "2026", "FOOTBALL", "fake", "tst", "primary", Map.of(), Map.of()
        );
        Instant start = Instant.parse("2026-08-21T19:00:00Z");

        FakeProvider provider = new FakeProvider(List.of(
                new SportsMatch(1, 1, null, "To be announced", "", null, null, null, start),
                new SportsMatch(2, 1, null, "Team A", "Team B", null, null, "  Estadio Nacional  ", null)
        ));

        List<SportsMatch> result = provider.fetchMatches(catalog);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().homeTeam()).isEqualTo("Por definir");
        assertThat(result.getFirst().awayTeam()).isEqualTo("Por definir");
        assertThat(result.getFirst().location()).isEqualTo("Estadio por definir");
    }
}
