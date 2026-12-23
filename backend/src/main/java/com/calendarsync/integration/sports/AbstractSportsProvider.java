package com.calendarsync.integration.sports;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

public abstract class AbstractSportsProvider {

    protected final RestClient restClient;

    protected AbstractSportsProvider() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    protected AbstractSportsProvider(RestClient restClient) {
        this.restClient = Objects.requireNonNull(restClient);
    }

    public abstract String providerKey();

    protected abstract List<SportsMatch> fetchRawMatches(CatalogDefinition catalog);

    public final List<SportsMatch> fetchMatches(CatalogDefinition catalog) {
        Objects.requireNonNull(catalog, "catalog no puede ser null");
        List<SportsMatch> rawMatches = fetchRawMatches(catalog);
        if (rawMatches == null || rawMatches.isEmpty()) {
            return List.of();
        }
        return rawMatches.stream()
                .filter(Objects::nonNull)
                .filter(match -> match.startAtUtc() != null)
                .map(this::normalizeMatch)
                .toList();
    }

    private SportsMatch normalizeMatch(SportsMatch match) {
        return new SportsMatch(
                match.matchNumber(),
                match.roundNumber(),
                match.group(),
                normalizeTeam(match.homeTeam()),
                normalizeTeam(match.awayTeam()),
                match.homeScore(),
                match.awayScore(),
                normalizeLocation(match.location()),
                match.startAtUtc()
        );
    }

    protected String normalizeTeam(String team) {
        if (team == null || team.isBlank() || "To be announced".equalsIgnoreCase(team.trim())) {
            return "Por definir";
        }
        return team.trim();
    }

    protected String normalizeLocation(String location) {
        if (location == null || location.isBlank()) {
            return "Estadio por definir";
        }
        return location.trim();
    }
}
