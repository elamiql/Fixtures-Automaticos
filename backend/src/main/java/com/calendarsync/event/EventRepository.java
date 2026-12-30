package com.calendarsync.event;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventRepository extends JpaRepository<EventEntity, UUID> {
    List<EventEntity> findAllByCalendarIdOrderByStartAtAsc(UUID calendarId);
    List<EventEntity> findAllByCalendarIdInOrderByStartAtAsc(Collection<UUID> calendarIds);
    List<EventEntity> findAllByCalendarIdInAndStartAtBetweenOrderByStartAtAsc(
            Collection<UUID> calendarIds,
            Instant from,
            Instant to
    );
    Optional<EventEntity> findByCalendarIdAndExternalEventId(UUID calendarId, String externalEventId);
    Optional<EventEntity> findByIdAndCalendarId(UUID id, UUID calendarId);
}
