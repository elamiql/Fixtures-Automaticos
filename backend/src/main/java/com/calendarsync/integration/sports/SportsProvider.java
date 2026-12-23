package com.calendarsync.integration.sports;

import java.util.List;

public interface SportsProvider {
    List<SportsMatch> fetchMatches(FixtureDefinition fixture);
}
