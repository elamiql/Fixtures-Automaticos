package com.calendarsync.integration.sports;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class FixtureDownloadProvider extends AbstractSportsProvider {

    private static final DateTimeFormatter DATE_UTC_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss'Z'");

    @Override
    public String providerKey() {
        return "fixturedownload";
    }

    @Override
    protected List<SportsMatch> fetchRawMatches(CatalogDefinition catalog) {
        String url = catalog.requireParam("url");
        List<RawMatch> rawMatches = restClient.get()
                .uri(url)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (rawMatches == null) {
            return List.of();
        }

        return rawMatches.stream()
                .map(raw -> new SportsMatch(
                        raw.matchNumber(),
                        raw.roundNumber(),
                        raw.group(),
                        raw.homeTeam(),
                        raw.awayTeam(),
                        raw.homeTeamScore(),
                        raw.awayTeamScore(),
                        raw.location(),
                        parseUtc(raw.dateUtc())
                ))
                .toList();
    }

    private Instant parseUtc(String dateUtc) {
        if (dateUtc == null || dateUtc.isBlank()) {
            return null;
        }
        LocalDateTime ldt = LocalDateTime.parse(dateUtc.trim(), DATE_UTC_FORMAT);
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
