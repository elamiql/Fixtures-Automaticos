package com.calendarsync.integration.sports;

public record FixtureDefinition(
        String key,
        String name,
        String seasonLabel,
        String url,
        String eventIdPrefix,
        String defaultCalendarId,
        boolean worldCupPhases
) {}
