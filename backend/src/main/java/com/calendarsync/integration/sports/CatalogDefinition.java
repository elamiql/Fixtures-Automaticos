package com.calendarsync.integration.sports;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CatalogDefinition(
        String key,
        String name,
        String team,
        String displayName,
        String season,
        String category,
        String provider,
        String eventIdPrefix,
        String defaultCalendarId,
        Map<String, String> params,
        Map<String, String> phaseLabels
) {
    private static final int DEFAULT_DURATION_MINUTES = 150;
    private static final int DEFAULT_REMINDER_MINUTES = 30;

    public CatalogDefinition {
        params = params != null ? Map.copyOf(params) : Map.of();
        phaseLabels = phaseLabels != null ? Map.copyOf(phaseLabels) : Map.of();
    }

    public String resolvedTitle() {
        if (displayName != null && !displayName.isBlank()) {
            return displayName.trim();
        }
        StringBuilder sb = new StringBuilder();
        if (team != null && !team.isBlank()) {
            sb.append(team.trim()).append(" — ");
        }
        sb.append(name != null ? name.trim() : key);
        if (season != null && !season.isBlank()) {
            sb.append(" ").append(season.trim());
        }
        return sb.toString();
    }

    public String param(String name) {
        return params.get(name);
    }

    public String requireParam(String name) {
        String value = params.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "El catálogo '" + key + "' no define el parámetro obligatorio '" + name + "'"
            );
        }
        return value;
    }

    public int durationMinutes() {
        return parseIntParam("durationMinutes", DEFAULT_DURATION_MINUTES);
    }

    public int reminderMinutes() {
        return parseIntParam("reminderMinutes", DEFAULT_REMINDER_MINUTES);
    }

    public String roundLabel() {
        String label = params.get("roundLabel");
        return (label != null && !label.isBlank()) ? label : "Jornada N°";
    }

    public boolean hasPhaseLabels() {
        return !phaseLabels.isEmpty();
    }

    public String phaseLabel(Integer roundNumber) {
        if (roundNumber == null) {
            return null;
        }
        return phaseLabels.get(String.valueOf(roundNumber));
    }

    private int parseIntParam(String name, int defaultValue) {
        String raw = params.get(name);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
