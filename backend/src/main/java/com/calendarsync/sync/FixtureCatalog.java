package com.calendarsync.sync;

import com.calendarsync.integration.sports.FixtureDefinition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class FixtureCatalog {

    private final List<FixtureDefinition> fixtures;

    public FixtureCatalog(
            @Value("${app.sync.barcelona-calendar-id}") String barcelonaCalendarId,
            @Value("${app.sync.mundial-calendar-id}") String mundialCalendarId
    ) {
        this.fixtures = List.of(
                new FixtureDefinition(
                        "laliga-barca",
                        "LaLiga",
                        "2026",
                        "https://fixturedownload.com/feed/json/la-liga-2026/fc-barcelona",
                        "laliga",
                        barcelonaCalendarId,
                        false
                ),
                new FixtureDefinition(
                        "ucl-barca",
                        "Champions League",
                        "2026",
                        "https://fixturedownload.com/feed/json/champions-league-2026/barcelona",
                        "ucl",
                        barcelonaCalendarId,
                        false
                ),
                new FixtureDefinition(
                        "mundial-2026",
                        "Mundial",
                        "2026",
                        "https://fixturedownload.com/feed/json/fifa-world-cup-2026",
                        "mundial2026match",
                        mundialCalendarId,
                        true
                )
        );
    }

    public List<FixtureDefinition> findAll() {
        return fixtures;
    }

    public Optional<FixtureDefinition> findByKey(String key) {
        return fixtures.stream()
                .filter(f -> f.key().equalsIgnoreCase(key))
                .findFirst();
    }
}
