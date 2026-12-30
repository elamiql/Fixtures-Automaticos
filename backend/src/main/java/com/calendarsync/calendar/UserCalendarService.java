package com.calendarsync.calendar;

import com.calendarsync.event.EventEntity;
import com.calendarsync.event.EventRepository;
import com.calendarsync.integration.google.GoogleCalendarAdapter;
import com.calendarsync.integration.google.GoogleTokenService;
import com.calendarsync.sync.SyncService;
import com.calendarsync.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class UserCalendarService {

    private final CalendarRepository calendarRepository;
    private final EventRepository eventRepository;
    private final CalendarShareRepository shareRepository;
    private final CalendarSubscriptionRepository subscriptionRepository;
    private final CalendarColorGenerator colorGenerator;
    private final SyncService syncService;
    private final GoogleTokenService googleTokenService;
    private final GoogleCalendarAdapter googleCalendarAdapter;

    public UserCalendarService(
            CalendarRepository calendarRepository,
            EventRepository eventRepository,
            CalendarShareRepository shareRepository,
            CalendarSubscriptionRepository subscriptionRepository,
            CalendarColorGenerator colorGenerator,
            SyncService syncService,
            GoogleTokenService googleTokenService,
            GoogleCalendarAdapter googleCalendarAdapter
    ) {
        this.calendarRepository = calendarRepository;
        this.eventRepository = eventRepository;
        this.shareRepository = shareRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.colorGenerator = colorGenerator;
        this.syncService = syncService;
        this.googleTokenService = googleTokenService;
        this.googleCalendarAdapter = googleCalendarAdapter;
    }

    public record CalendarDto(
            UUID id,
            String title,
            String description,
            String type,
            String category,
            String colorHex,
            boolean isPublic,
            boolean owner
    ) {}

    public record EventDto(
            UUID id,
            UUID calendarId,
            String title,
            String description,
            String location,
            Instant startAt,
            Instant endAt,
            Integer reminderMinutes
    ) {}

    public record ShareLinkDto(
            UUID shareToken,
            UUID calendarId,
            String sharePath
    ) {}

    public record SharedCalendarView(
            CalendarDto calendar,
            List<EventDto> events
    ) {}

    public record ConsolidatedEventDto(
            UUID eventId,
            UUID calendarId,
            String calendarTitle,
            String calendarColorHex,
            String calendarType,
            String title,
            String description,
            String location,
            Instant startAt,
            Instant endAt,
            Integer reminderMinutes
    ) {}

    public List<ConsolidatedEventDto> listMyConsolidatedEvents(User user, Instant from, Instant to) {
        Map<UUID, CalendarEntity> accessibleCalendars = new LinkedHashMap<>();

        for (CalendarEntity owned : calendarRepository.findAllByOwnerIdOrderByCreatedAtDesc(user.getId())) {
            accessibleCalendars.put(owned.getId(), owned);
        }

        List<UUID> subscribedIds = subscriptionRepository.findAllByUserId(user.getId()).stream()
                .map(CalendarSubscription::getCalendarId)
                .filter(id -> !accessibleCalendars.containsKey(id))
                .toList();

        if (!subscribedIds.isEmpty()) {
            for (CalendarEntity subscribed : calendarRepository.findAllById(subscribedIds)) {
                accessibleCalendars.put(subscribed.getId(), subscribed);
            }
        }

        if (accessibleCalendars.isEmpty()) {
            return List.of();
        }

        List<EventEntity> events = (from != null && to != null)
                ? eventRepository.findAllByCalendarIdInAndStartAtBetweenOrderByStartAtAsc(
                        accessibleCalendars.keySet(), from, to)
                : eventRepository.findAllByCalendarIdInOrderByStartAtAsc(accessibleCalendars.keySet());

        return events.stream()
                .map(e -> {
                    CalendarEntity cal = accessibleCalendars.get(e.getCalendarId());
                    String calTitle = cal != null ? cal.getTitle() : "Calendario";
                    String calType = cal != null ? cal.getType() : "USER";
                    EventDto base = toEventDto(e);
                    return new ConsolidatedEventDto(
                            base.id(),
                            base.calendarId(),
                            calTitle,
                            colorGenerator.colorForName(calTitle),
                            calType,
                            base.title(),
                            base.description(),
                            base.location(),
                            base.startAt(),
                            base.endAt(),
                            base.reminderMinutes()
                    );
                })
                .toList();
    }

    public List<CalendarDto> listMyCalendars(User user) {
        return calendarRepository.findAllByOwnerIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(c -> toDto(c, user.getId()))
                .toList();
    }

    @Transactional
    public CalendarDto createCalendar(User user, String title, String description, String category, boolean isPublic) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("El título del calendario es obligatorio.");
        }
        CalendarEntity entity = new CalendarEntity();
        entity.setOwnerId(user.getId());
        entity.setTitle(title.trim());
        entity.setDescription(description != null ? description.trim() : null);
        entity.setType("USER");
        entity.setCategory(category != null && !category.isBlank() ? category.trim().toUpperCase() : "CUSTOM");
        entity.setPublic(isPublic);
        entity = calendarRepository.save(entity);
        return toDto(entity, user.getId());
    }

    @Transactional
    public CalendarDto updateCalendar(User user, UUID calendarId, String title, String description, String category, Boolean isPublic) {
        CalendarEntity entity = requireOwnedCalendar(user, calendarId);
        if (title != null && !title.isBlank()) {
            entity.setTitle(title.trim());
        }
        if (description != null) {
            entity.setDescription(description.trim());
        }
        if (category != null && !category.isBlank()) {
            entity.setCategory(category.trim().toUpperCase());
        }
        if (isPublic != null) {
            entity.setPublic(isPublic);
        }
        entity = calendarRepository.save(entity);
        return toDto(entity, user.getId());
    }

    @Transactional
    public void deleteCalendar(User user, UUID calendarId) {
        CalendarEntity entity = requireOwnedCalendar(user, calendarId);
        subscriptionRepository.findByUserIdAndCalendarId(user.getId(), calendarId).ifPresent(sub -> {
            if (sub.getGoogleCalendarId() != null && !sub.getGoogleCalendarId().isBlank()) {
                try {
                    String accessToken = googleTokenService.getFreshAccessToken(user);
                    googleCalendarAdapter.deleteCalendar(accessToken, sub.getGoogleCalendarId());
                } catch (Exception ignored) {
                    // Continuamos borrando el calendario en BD aunque Google falle.
                }
            }
        });
        calendarRepository.delete(entity);
    }

    public List<EventDto> listEvents(UUID calendarId) {
        return eventRepository.findAllByCalendarIdOrderByStartAtAsc(calendarId).stream()
                .map(this::toEventDto)
                .toList();
    }

    @Transactional
    public EventDto createEvent(
            User user,
            UUID calendarId,
            String title,
            String description,
            String location,
            Instant startAt,
            Instant endAt,
            Integer reminderMinutes
    ) {
        CalendarEntity calendar = requireOwnedCalendar(user, calendarId);
        validateEventFields(title, startAt, endAt);

        EventEntity event = new EventEntity();
        event.setCalendarId(calendar.getId());
        event.setCreatedBy(user.getId());
        event.setTitle(title.trim());
        event.setDescription(description);
        event.setLocation(location);
        event.setStartAt(startAt);
        event.setEndAt(endAt);

        Map<String, Object> metadata = new HashMap<>();
        if (reminderMinutes != null) {
            metadata.put("reminderMinutes", reminderMinutes);
        }
        event.setMetadata(metadata);

        event = eventRepository.save(event);
        syncService.propagateCalendarToSubscribers(calendar);
        return toEventDto(event);
    }

    @Transactional
    public EventDto updateEvent(
            User user,
            UUID calendarId,
            UUID eventId,
            String title,
            String description,
            String location,
            Instant startAt,
            Instant endAt,
            Integer reminderMinutes
    ) {
        CalendarEntity calendar = requireOwnedCalendar(user, calendarId);
        EventEntity event = eventRepository.findByIdAndCalendarId(eventId, calendarId)
                .orElseThrow(() -> new IllegalArgumentException("Evento no encontrado."));
        if (event.getCreatedBy() != null && !event.getCreatedBy().equals(user.getId())) {
            throw new IllegalStateException("No tienes permiso para editar este evento.");
        }
        validateEventFields(title, startAt, endAt);

        event.setTitle(title.trim());
        event.setDescription(description);
        event.setLocation(location);
        event.setStartAt(startAt);
        event.setEndAt(endAt);
        if (reminderMinutes != null) {
            Map<String, Object> metadata = new HashMap<>(event.getMetadata());
            metadata.put("reminderMinutes", reminderMinutes);
            event.setMetadata(metadata);
        }

        event = eventRepository.save(event);
        syncService.propagateCalendarToSubscribers(calendar);
        return toEventDto(event);
    }

    @Transactional
    public void deleteEvent(User user, UUID calendarId, UUID eventId) {
        requireOwnedCalendar(user, calendarId);
        EventEntity event = eventRepository.findByIdAndCalendarId(eventId, calendarId)
                .orElseThrow(() -> new IllegalArgumentException("Evento no encontrado."));
        if (event.getCreatedBy() != null && !event.getCreatedBy().equals(user.getId())) {
            throw new IllegalStateException("No tienes permiso para eliminar este evento.");
        }
        syncService.propagateEventDeletion(event.getId());
        eventRepository.delete(event);
    }

    @Transactional
    public ShareLinkDto getOrCreateShareLink(User user, UUID calendarId) {
        CalendarEntity calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new IllegalArgumentException("Calendario no encontrado."));
        boolean canShare = "OFFICIAL".equals(calendar.getType())
                || (calendar.getOwnerId() != null && calendar.getOwnerId().equals(user.getId()));
        if (!canShare) {
            throw new IllegalStateException("No tienes permiso para compartir este calendario.");
        }

        CalendarShare share = shareRepository.findFirstByCalendarIdAndInvitedEmailIsNull(calendarId)
                .orElseGet(() -> {
                    CalendarShare created = new CalendarShare();
                    created.setCalendarId(calendarId);
                    created.setShareToken(UUID.randomUUID());
                    created.setPermission("SYNC");
                    return shareRepository.save(created);
                });

        return new ShareLinkDto(share.getShareToken(), calendarId, "/share/" + share.getShareToken());
    }

    public SharedCalendarView getSharedCalendar(UUID shareToken, User viewer) {
        CalendarShare share = shareRepository.findByShareToken(shareToken)
                .orElseThrow(() -> new IllegalArgumentException("Enlace compartido inválido o expirado."));
        if (share.getExpiresAt() != null && share.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalStateException("El enlace compartido ha expirado.");
        }
        CalendarEntity calendar = calendarRepository.findById(share.getCalendarId())
                .orElseThrow(() -> new IllegalArgumentException("Calendario no encontrado."));
        List<EventDto> events = listEvents(calendar.getId());
        UUID viewerId = viewer != null ? viewer.getId() : null;
        return new SharedCalendarView(toDto(calendar, viewerId), events);
    }

    public SyncService.SyncReport subscribeToSharedCalendar(User user, UUID shareToken, boolean syncToGoogle) {
        CalendarShare share = shareRepository.findByShareToken(shareToken)
                .orElseThrow(() -> new IllegalArgumentException("Enlace compartido inválido o expirado."));
        CalendarEntity calendar = calendarRepository.findById(share.getCalendarId())
                .orElseThrow(() -> new IllegalArgumentException("Calendario no encontrado."));

        if (!syncToGoogle) {
            CalendarSubscription sub = subscriptionRepository
                    .findByUserIdAndCalendarId(user.getId(), calendar.getId())
                    .orElseGet(() -> {
                        CalendarSubscription created = new CalendarSubscription();
                        created.setUserId(user.getId());
                        created.setCalendarId(calendar.getId());
                        return created;
                    });
            sub.setSyncToGoogle(false);
            subscriptionRepository.save(sub);
            return new SyncService.SyncReport(
                    calendar.getId().toString(),
                    calendar.getTitle(),
                    null,
                    colorGenerator.colorForName(calendar.getTitle()),
                    eventRepository.findAllByCalendarIdOrderByStartAtAsc(calendar.getId()).size(),
                    0, 0, 0, 0, List.of()
            );
        }

        String accessToken = googleTokenService.getFreshAccessToken(user);
        String tagKey = calendar.getExternalId() != null ? calendar.getExternalId() : calendar.getId().toString();
        CalendarSubscription sub = syncService.ensureUserSubscription(user, calendar, tagKey, accessToken);
        return syncService.syncSubscriptionToGoogle(accessToken, calendar, sub, "shr", tagKey);
    }

    private CalendarEntity requireOwnedCalendar(User user, UUID calendarId) {
        CalendarEntity entity = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new IllegalArgumentException("Calendario no encontrado."));
        if (entity.getOwnerId() == null || !entity.getOwnerId().equals(user.getId())) {
            throw new IllegalStateException("No tienes permiso para modificar este calendario.");
        }
        return entity;
    }

    private void validateEventFields(String title, Instant startAt, Instant endAt) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("El título del evento es obligatorio.");
        }
        if (startAt == null || endAt == null || !endAt.isAfter(startAt)) {
            throw new IllegalArgumentException("La fecha de fin debe ser posterior a la fecha de inicio.");
        }
    }

    private CalendarDto toDto(CalendarEntity c, UUID currentUserId) {
        boolean isOwner = currentUserId != null && currentUserId.equals(c.getOwnerId());
        return new CalendarDto(
                c.getId(),
                c.getTitle(),
                c.getDescription(),
                c.getType(),
                c.getCategory(),
                colorGenerator.colorForName(c.getTitle()),
                c.isPublic(),
                isOwner
        );
    }

    private EventDto toEventDto(EventEntity e) {
        Integer reminder = null;
        if (e.getMetadata() != null && e.getMetadata().get("reminderMinutes") instanceof Number n) {
            reminder = n.intValue();
        }
        return new EventDto(
                e.getId(),
                e.getCalendarId(),
                e.getTitle(),
                e.getDescription(),
                e.getLocation(),
                e.getStartAt(),
                e.getEndAt(),
                reminder
        );
    }
}
