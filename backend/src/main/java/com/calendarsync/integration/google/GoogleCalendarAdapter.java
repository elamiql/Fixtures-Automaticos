package com.calendarsync.integration.google;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class GoogleCalendarAdapter {

    private static final Logger log = LoggerFactory.getLogger(GoogleCalendarAdapter.class);
    private static final String CALENDAR_BASE_URL = "https://www.googleapis.com/calendar/v3";

    private final RestClient restClient;

    public GoogleCalendarAdapter() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder()
                .baseUrl(CALENDAR_BASE_URL)
                .requestFactory(factory)
                .build();
    }

    public enum UpsertResult {
        CREATED,
        UPDATED
    }

    public record GoogleCalendarSummary(String id, String summary, String description) {}

    public List<GoogleCalendarSummary> listAppCalendars(String accessToken) {
        CalendarListResponse response = restClient.get()
                .uri("/users/me/calendarList")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(CalendarListResponse.class);
        if (response == null || response.items() == null) {
            return List.of();
        }
        return response.items().stream()
                .filter(item -> item.id() != null && !item.id().isBlank())
                .map(item -> new GoogleCalendarSummary(item.id(), item.summary(), item.description()))
                .toList();
    }

    public String createSecondaryCalendar(String accessToken, String summary, String description, String backgroundColorHex) {
        Map<String, Object> body = Map.of(
                "summary", summary,
                "description", description != null ? description : "",
                "timeZone", "UTC"
        );
        CreatedCalendarResponse created = restClient.post()
                .uri("/calendars")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(CreatedCalendarResponse.class);

        if (created == null || created.id() == null || created.id().isBlank()) {
            throw new IllegalStateException("Google Calendar no devolvió un ID al crear el calendario.");
        }

        if (backgroundColorHex != null && !backgroundColorHex.isBlank()) {
            applyCalendarColor(accessToken, created.id(), backgroundColorHex);
        }
        return created.id();
    }

    public void applyCalendarColor(String accessToken, String calendarId, String backgroundColorHex) {
        try {
            Map<String, Object> colorBody = Map.of(
                    "backgroundColor", backgroundColorHex,
                    "foregroundColor", "#ffffff"
            );
            restClient.put()
                    .uri(uriBuilder -> uriBuilder
                            .path("/users/me/calendarList/{calendarId}")
                            .queryParam("colorRgbFormat", true)
                            .build(calendarId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(colorBody)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.warn("No se pudo aplicar el color {} al calendario {}: {}", backgroundColorHex, calendarId, e.getMessage());
        }
    }

    public void deleteCalendar(String accessToken, String calendarId) {
        try {
            restClient.delete()
                    .uri("/calendars/{calendarId}", calendarId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Gone ignored) {
            // Si el usuario ya eliminó el calendario manualmente en Google Calendar, continuamos limpiando la BD.
        }
    }

    public UpsertResult upsertEvent(String accessToken, String calendarId, String eventId, Map<String, Object> body) {
        try {
            restClient.post()
                    .uri("/calendars/{calendarId}/events", calendarId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            return UpsertResult.CREATED;
        } catch (HttpClientErrorException.Conflict conflict) {
            restClient.put()
                    .uri("/calendars/{calendarId}/events/{eventId}", calendarId, eventId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            return UpsertResult.UPDATED;
        }
    }

    public void deleteEvent(String accessToken, String calendarId, String eventId) {
        try {
            restClient.delete()
                    .uri("/calendars/{calendarId}/events/{eventId}", calendarId, eventId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Gone ignored) {
            // Evento ya eliminado previamente en Google Calendar.
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CreatedCalendarResponse(String id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CalendarListResponse(List<CalendarListItem> items) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CalendarListItem(String id, String summary, String description) {}
}
