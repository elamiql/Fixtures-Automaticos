package com.calendarsync.integration.google;

import com.calendarsync.event.SyncableEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GoogleEventMapperTest {

    private final GoogleEventMapper mapper = new GoogleEventMapper();

    @Test
    void padsShortPrefixesToMeetGoogleMinLengthFive() {
        String eventId = mapper.buildGoogleEventId("ucl", "1");

        assertThat(eventId).isEqualTo("ucl001");
        assertThat(eventId.length()).isGreaterThanOrEqualTo(5);
    }

    @Test
    void sanitizesNonBase32HexCharactersFromEventId() {
        String eventId = mapper.buildGoogleEventId("WC-2026_xyz!", "42");

        assertThat(eventId).matches("[a-v0-9]{5,}");
        assertThat(eventId).isEqualTo("c202642");
    }

    @Test
    @SuppressWarnings("unchecked")
    void mapsGenericUserEventWithCustomReminderAndDuration() {
        SyncableEvent movieEvent = new SyncableEvent(
                "marvel-1",
                "Estreno Avengers: Secret Wars",
                "Preventa en cine IMAX",
                "Cineplanet",
                Instant.parse("2027-05-07T20:00:00Z"),
                Instant.parse("2027-05-07T22:45:00Z"),
                60
        );

        String eventId = mapper.buildGoogleEventId("cine", movieEvent.externalId());
        Map<String, Object> body = mapper.toGoogleEventBody(eventId, movieEvent);

        assertThat(body.get("id")).isEqualTo("cinemarvel1");
        assertThat(body.get("summary")).isEqualTo("Estreno Avengers: Secret Wars");
        assertThat(body.get("description")).isEqualTo("Preventa en cine IMAX");
        assertThat(body.get("location")).isEqualTo("Cineplanet");
        assertThat(((Map<String, Object>) body.get("end")).get("dateTime")).isEqualTo("2027-05-07T22:45:00Z");

        Map<String, Object> reminders = (Map<String, Object>) body.get("reminders");
        assertThat(reminders.get("useDefault")).isEqualTo(false);
        List<Map<String, Object>> overrides = (List<Map<String, Object>>) reminders.get("overrides");
        assertThat(overrides.getFirst().get("minutes")).isEqualTo(60);
    }

    @Test
    @SuppressWarnings("unchecked")
    void usesDefaultGoogleRemindersWhenReminderMinutesIsNull() {
        SyncableEvent event = new SyncableEvent(
                "evt99",
                "Lanzamiento GTA VI",
                null,
                null,
                Instant.parse("2026-11-19T12:00:00Z"),
                Instant.parse("2026-11-19T13:00:00Z"),
                null
        );

        Map<String, Object> body = mapper.toGoogleEventBody("gamesevt99", event);
        Map<String, Object> reminders = (Map<String, Object>) body.get("reminders");

        assertThat(reminders.get("useDefault")).isEqualTo(true);
        assertThat(body).doesNotContainKeys("description", "location");
    }
}
