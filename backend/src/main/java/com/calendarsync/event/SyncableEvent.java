package com.calendarsync.event;

import java.time.Instant;

public record SyncableEvent(
        String externalId,
        String title,
        String description,
        String location,
        Instant startAtUtc,
        Instant endAtUtc,
        Integer reminderMinutes
) {}
