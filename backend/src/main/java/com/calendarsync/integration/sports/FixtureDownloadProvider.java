package com.calendarsync.integration.sports;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class FixtureDownloadProvider implements SportsProvider {

    private static final DateTimeFormatter DATE_UTC_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss'Z'");

    private final RestClient restClient;

    public FixtureDownloadProvider() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    @Override
    public List<SportsMatch> fetchMatches(FixtureDefinition fixture) {
        List<RawMatch> rawMatches = restClient.get()
                .uri(fixture.url())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (rawMatches == null) {
            return List.of();
        }

        return rawMatches.stream()
                .filter(raw -> raw.dateUtc() != null && !raw.dateUtc().isBlank())
                .map(raw -> new SportsMatch(
                        raw.matchNumber(),
                        raw.roundNumber(),
                        raw.group(),
                        normalizeTeam(raw.homeTeam()),
                        normalizeTeam(raw.awayTeam()),
                        raw.homeTeamScore(),
                        raw.awayTeamScore(),
                        normalizeLocation(raw.location()),
                        parseUtc(raw.dateUtc())
                ))
                .toList();
    }

    private String normalizeTeam(String team) {
        if (team == null || team.isBlank() || "To be announced".equalsIgnoreCase(team)) {
            return "Por definir";
        }
        return team;
    }

    private String normalizeLocation(String location) {
        if (location == null || location.isBlank()) {
            return "Estadio por definir";
        }
        return location;
    }

    private Instant parseUtc(String dateUtc) {
        LocalDateTime ldt = LocalDateTime.parse(dateUtc, DATE_UTC_FORMAT);
        return ldt.toInstant(ZoneOffset.UTC);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RawMatch(
            @JsonProperty("MatchNumber") int matchNumber,
            @JsonProperty("RoundNumber") Integer roundNumber,
            @JsonProperty("DateUtc") String dateUtc,
            @JsonProperty("Location") String location,
            @JsonProperty("HomeTeam") String homeTeam,
            @JsonProperty("AwayTeam") String awayTeam,
            @JsonProperty("Group") String group,
            @JsonProperty("HomeTeamScore") Integer homeTeamScore,
            @JsonProperty("AwayTeamScore") Integer awayTeamScore
    ) {}
}
