package com.calendarsync.calendar;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CalendarRepository extends JpaRepository<CalendarEntity, UUID> {
    Optional<CalendarEntity> findFirstByTypeAndExternalId(String type, String externalId);
    List<CalendarEntity> findAllByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
}
