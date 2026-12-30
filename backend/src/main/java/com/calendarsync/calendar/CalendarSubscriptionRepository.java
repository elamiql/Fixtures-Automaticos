package com.calendarsync.calendar;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CalendarSubscriptionRepository extends JpaRepository<CalendarSubscription, UUID> {
    List<CalendarSubscription> findAllByUserId(UUID userId);
    List<CalendarSubscription> findAllByCalendarIdAndSyncToGoogleTrue(UUID calendarId);
    List<CalendarSubscription> findAllBySyncToGoogleTrue();
    Optional<CalendarSubscription> findByUserIdAndCalendarId(UUID userId, UUID calendarId);
}
