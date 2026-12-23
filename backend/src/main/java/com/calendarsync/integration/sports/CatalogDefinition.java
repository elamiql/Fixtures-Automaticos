package com.calendarsync.integration.sports;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CatalogDefinition(
        String key,
        String name,
        String season,
        String category,
        String provider,
        String eventIdPrefix,
        String defaultCalendarId,
        Map<String, String> params
) {
    public CatalogDefinition {
        params = params != null ? Map.copyOf(params) : Map.of();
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

    public boolean isWorldCupPhases() {
        return Boolean.parseBoolean(params.getOrDefault("worldCupPhases", "false"));
    }
}
