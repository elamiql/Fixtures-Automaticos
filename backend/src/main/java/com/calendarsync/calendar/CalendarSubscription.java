package com.calendarsync.calendar;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "calendar_subscriptions")
public class CalendarSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "calendar_id", nullable = false)
    private UUID calendarId;

    @Column(name = "sync_to_google", nullable = false)
    private boolean syncToGoogle = true;

    @Column(name = "google_calendar_id")
    private String googleCalendarId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public UUID getCalendarId() {
        return calendarId;
    }

    public void setCalendarId(UUID calendarId) {
        this.calendarId = calendarId;
    }

    public boolean isSyncToGoogle() {
        return syncToGoogle;
    }

    public void setSyncToGoogle(boolean syncToGoogle) {
        this.syncToGoogle = syncToGoogle;
    }

    public String getGoogleCalendarId() {
        return googleCalendarId;
    }

    public void setGoogleCalendarId(String googleCalendarId) {
        this.googleCalendarId = googleCalendarId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
