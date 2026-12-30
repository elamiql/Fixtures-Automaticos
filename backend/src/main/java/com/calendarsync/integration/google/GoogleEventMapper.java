package com.calendarsync.integration.google;

import com.calendarsync.event.SyncableEvent;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class GoogleEventMapper {

    /**
     * Construye un ID válido para Google Calendar API:
     * entre 5 y 1024 caracteres usando únicamente el alfabeto base32hex (a-v, 0-9).
     */
    public String buildGoogleEventId(String prefix, String externalId) {
        String cleanPrefix = sanitizeBase32Hex(prefix);
        String cleanExternal = sanitizeBase32Hex(externalId);

        if (cleanPrefix.isEmpty() && cleanExternal.isEmpty()) {
            throw new IllegalArgumentException("No se pudo generar un google_event_id válido: prefijo e ID vacíos.");
        }

        String rawId = cleanPrefix + cleanExternal;
        if (rawId.length() < 5) {
            if (cleanExternal.matches("\\d+")) {
                int padWidth = Math.max(3, 5 - cleanPrefix.length());
                rawId = cleanPrefix + String.format("%0" + padWidth + "d", Long.parseLong(cleanExternal));
            } else {
                rawId = rawId + "0".repeat(5 - rawId.length());
            }
        }
        return rawId.length() > 1024 ? rawId.substring(0, 1024) : rawId;
    }

    public Map<String, Object> toGoogleEventBody(String googleEventId, SyncableEvent event) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", googleEventId);
        body.put("summary", event.title());
        if (event.location() != null && !event.location().isBlank()) {
            body.put("location", event.location());
        }
        if (event.description() != null && !event.description().isBlank()) {
            body.put("description", event.description());
        }
        body.put("start", Map.of("dateTime", event.startAtUtc().toString(), "timeZone", "UTC"));
        body.put("end", Map.of("dateTime", event.endAtUtc().toString(), "timeZone", "UTC"));

        if (event.reminderMinutes() != null && event.reminderMinutes() >= 0) {
            body.put("reminders", Map.of(
                    "useDefault", false,
                    "overrides", List.of(Map.of("method", "popup", "minutes", event.reminderMinutes()))
            ));
        } else {
            body.put("reminders", Map.of("useDefault", true));
        }
        return body;
    }

    private String sanitizeBase32Hex(String input) {
        if (input == null) {
            return "";
        }
        return input.toLowerCase(Locale.ROOT).replaceAll("[^a-v0-9]", "");
    }
}
