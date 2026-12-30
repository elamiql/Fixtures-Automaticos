package com.calendarsync.calendar;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CalendarShareRepository extends JpaRepository<CalendarShare, UUID> {
    Optional<CalendarShare> findByShareToken(UUID shareToken);
    Optional<CalendarShare> findFirstByCalendarIdAndInvitedEmailIsNull(UUID calendarId);
}
