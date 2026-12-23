package com.calendarsync.sync;

import com.calendarsync.integration.sports.CatalogDefinition;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogLoaderTest {

    @Test
    void loadsCatalogsFromJsonAndResolvesEnvPlaceholders() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("SYNC_CALENDAR_BARCELONA_ID", "barca-cal-123");

        CatalogLoader loader = new CatalogLoader(
                new ObjectMapper(),
                new DefaultResourceLoader(),
                env,
                "classpath:catalogs.json"
        );

        assertThat(loader.findAll()).hasSize(3);

        CatalogDefinition laliga = loader.findByKey("laliga-barca").orElseThrow();
        assertThat(laliga.provider()).isEqualTo("fixturedownload");
        assertThat(laliga.defaultCalendarId()).isEqualTo("barca-cal-123");
        assertThat(laliga.requireParam("url")).contains("la-liga-2026");

        CatalogDefinition mundial = loader.findByKey("mundial-2026").orElseThrow();
        assertThat(mundial.defaultCalendarId()).isEqualTo("primary");
        assertThat(mundial.isWorldCupPhases()).isTrue();
    }
}
