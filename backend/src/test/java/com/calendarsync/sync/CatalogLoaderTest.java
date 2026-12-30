package com.calendarsync.sync;

import com.calendarsync.integration.sports.CatalogDefinition;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.env.MockEnvironment;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;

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
        assertThat(mundial.hasPhaseLabels()).isTrue();
        assertThat(mundial.phaseLabel(8)).isEqualTo("Final");
    }

    @Test
    void reloadsAutomaticallyWhenExternalFileChanges(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("catalogs.json");
        Files.writeString(file, """
                [
                  {
                    "key": "cat-1",
                    "name": "Liga Uno",
                    "season": "2026",
                    "category": "FOOTBALL",
                    "provider": "fixturedownload",
                    "eventIdPrefix": "liga1",
                    "params": { "url": "https://example.com/1" }
                  }
                ]
                """);
        Files.setLastModifiedTime(file, FileTime.from(Instant.now().minusSeconds(10)));

        CatalogLoader loader = new CatalogLoader(
                new ObjectMapper(),
                new DefaultResourceLoader(),
                new MockEnvironment(),
                file.toUri().toString()
        );
        assertThat(loader.findAll()).hasSize(1);

        Files.writeString(file, """
                [
                  {
                    "key": "cat-1",
                    "name": "Liga Uno",
                    "season": "2026",
                    "category": "FOOTBALL",
                    "provider": "fixturedownload",
                    "eventIdPrefix": "liga1",
                    "params": { "url": "https://example.com/1" }
                  },
                  {
                    "key": "cat-2",
                    "name": "Liga Dos",
                    "season": "2026",
                    "category": "FOOTBALL",
                    "provider": "fixturedownload",
                    "eventIdPrefix": "liga2",
                    "params": { "url": "https://example.com/2" }
                  }
                ]
                """);
        Files.setLastModifiedTime(file, FileTime.from(Instant.now().plusSeconds(5)));

        assertThat(loader.findAll()).hasSize(2);
        assertThat(loader.findByKey("cat-2")).isPresent();
    }
}
