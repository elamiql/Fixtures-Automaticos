package com.calendarsync.integration.sports;

import java.time.Instant;

public record SportsMatch(
        int matchNumber,
        Integer roundNumber,
        String group,
        String homeTeam,
        String awayTeam,
        Integer homeScore,
        Integer awayScore,
        String location,
        Instant startAtUtc
) {}
