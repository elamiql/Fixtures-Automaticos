package com.calendarsync.integration.google;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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

    public String createSecondaryCalendar(String accessToken, String summary, String description) {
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
        return created.id();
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

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CreatedCalendarResponse(String id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CalendarListResponse(List<CalendarListItem> items) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CalendarListItem(String id, String summary, String description) {}
}
