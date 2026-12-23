package com.calendarsync.integration.google;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class GoogleCalendarAdapter {

    private static final String CALENDAR_BASE_URL = "https://www.googleapis.com/calendar/v3";

    private final RestClient restClient;

    public GoogleCalendarAdapter() {
        this.restClient = RestClient.builder()
                .baseUrl(CALENDAR_BASE_URL)
                .build();
    }

    public enum UpsertResult {
        CREATED,
        UPDATED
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
}
