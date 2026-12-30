package com.calendarsync.calendar;

import com.calendarsync.sync.SyncService;
import com.calendarsync.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class UserCalendarController {

    private final UserCalendarService userCalendarService;

    public UserCalendarController(UserCalendarService userCalendarService) {
        this.userCalendarService = userCalendarService;
    }

    public record CreateCalendarRequest(String title, String description, String category, boolean isPublic) {}
    public record UpdateCalendarRequest(String title, String description, String category, Boolean isPublic) {}
    public record EventRequest(
            String title,
            String description,
            String location,
            Instant startAt,
            Instant endAt,
            Integer reminderMinutes
    ) {}
    public record SubscribeRequest(boolean syncToGoogle) {}

    @GetMapping("/my-events")
    public List<UserCalendarService.ConsolidatedEventDto> listMyEvents(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to
    ) {
        return userCalendarService.listMyConsolidatedEvents(user, from, to);
    }

    @GetMapping("/calendars")
    public List<UserCalendarService.CalendarDto> listMine(@AuthenticationPrincipal User user) {
        return userCalendarService.listMyCalendars(user);
    }

    @PostMapping("/calendars")
    @ResponseStatus(HttpStatus.CREATED)
    public UserCalendarService.CalendarDto create(
            @AuthenticationPrincipal User user,
            @RequestBody CreateCalendarRequest request
    ) {
        return userCalendarService.createCalendar(
                user, request.title(), request.description(), request.category(), request.isPublic()
        );
    }

    @PutMapping("/calendars/{calendarId}")
    public UserCalendarService.CalendarDto update(
            @AuthenticationPrincipal User user,
            @PathVariable UUID calendarId,
            @RequestBody UpdateCalendarRequest request
    ) {
        return userCalendarService.updateCalendar(
                user, calendarId, request.title(), request.description(), request.category(), request.isPublic()
        );
    }

    @DeleteMapping("/calendars/{calendarId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User user,
            @PathVariable UUID calendarId
    ) {
        userCalendarService.deleteCalendar(user, calendarId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/calendars/{calendarId}/events")
    public List<UserCalendarService.EventDto> listEvents(@PathVariable UUID calendarId) {
        return userCalendarService.listEvents(calendarId);
    }

    @PostMapping("/calendars/{calendarId}/events")
    @ResponseStatus(HttpStatus.CREATED)
    public UserCalendarService.EventDto createEvent(
            @AuthenticationPrincipal User user,
            @PathVariable UUID calendarId,
            @RequestBody EventRequest request
    ) {
        return userCalendarService.createEvent(
                user, calendarId, request.title(), request.description(), request.location(),
                request.startAt(), request.endAt(), request.reminderMinutes()
        );
    }

    @PutMapping("/calendars/{calendarId}/events/{eventId}")
    public UserCalendarService.EventDto updateEvent(
            @AuthenticationPrincipal User user,
            @PathVariable UUID calendarId,
            @PathVariable UUID eventId,
            @RequestBody EventRequest request
    ) {
        return userCalendarService.updateEvent(
                user, calendarId, eventId, request.title(), request.description(), request.location(),
                request.startAt(), request.endAt(), request.reminderMinutes()
        );
    }

    @DeleteMapping("/calendars/{calendarId}/events/{eventId}")
    public ResponseEntity<Void> deleteEvent(
            @AuthenticationPrincipal User user,
            @PathVariable UUID calendarId,
            @PathVariable UUID eventId
    ) {
        userCalendarService.deleteEvent(user, calendarId, eventId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/calendars/{calendarId}/share")
    public UserCalendarService.ShareLinkDto shareCalendar(
            @AuthenticationPrincipal User user,
            @PathVariable UUID calendarId
    ) {
        return userCalendarService.getOrCreateShareLink(user, calendarId);
    }

    @GetMapping("/shared/{shareToken}")
    public UserCalendarService.SharedCalendarView getShared(
            @PathVariable UUID shareToken,
            @AuthenticationPrincipal User user
    ) {
        return userCalendarService.getSharedCalendar(shareToken, user);
    }

    @PostMapping("/shared/{shareToken}/subscribe")
    public SyncService.SyncReport subscribeShared(
            @AuthenticationPrincipal User user,
            @PathVariable UUID shareToken,
            @RequestBody(required = false) SubscribeRequest request
    ) {
        boolean syncToGoogle = request == null || request.syncToGoogle();
        return userCalendarService.subscribeToSharedCalendar(user, shareToken, syncToGoogle);
    }
}
