package com.calendarsync.sync;

import com.calendarsync.calendar.CalendarColorGenerator;
import com.calendarsync.calendar.CalendarEntity;
import com.calendarsync.calendar.CalendarRepository;
import com.calendarsync.calendar.CalendarSubscription;
import com.calendarsync.calendar.CalendarSubscriptionRepository;
import com.calendarsync.event.EventEntity;
import com.calendarsync.event.EventRepository;
import com.calendarsync.event.SyncableEvent;
import com.calendarsync.integration.google.GoogleCalendarAdapter;
import com.calendarsync.integration.google.GoogleEventMapper;
import com.calendarsync.integration.google.GoogleTokenService;
import com.calendarsync.integration.sports.AbstractSportsProvider;
import com.calendarsync.integration.sports.CatalogDefinition;
import com.calendarsync.integration.sports.SportsEventFactory;
import com.calendarsync.integration.sports.SportsMatch;
import com.calendarsync.integration.sports.SportsProviderRegistry;
import com.calendarsync.user.User;
import com.calendarsync.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SyncService {

    private static final Logger log = LoggerFactory.getLogger(SyncService.class);
    private static final String OFFICIAL_TYPE = "OFFICIAL";

    private final CatalogLoader catalogLoader;
    private final SportsProviderRegistry providerRegistry;
    private final SportsEventFactory sportsEventFactory;
    private final CalendarRepository calendarRepository;
    private final CalendarSubscriptionRepository subscriptionRepository;
    private final EventRepository eventRepository;
    private final UserEventSyncRepository userEventSyncRepository;
    private final UserRepository userRepository;
    private final CalendarColorGenerator colorGenerator;
    private final GoogleTokenService googleTokenService;
    private final GoogleEventMapper googleEventMapper;
    private final GoogleCalendarAdapter googleCalendarAdapter;
    private final long delayMs;

    public SyncService(
            CatalogLoader catalogLoader,
            SportsProviderRegistry providerRegistry,
            SportsEventFactory sportsEventFactory,
            CalendarRepository calendarRepository,
            CalendarSubscriptionRepository subscriptionRepository,
            EventRepository eventRepository,
            UserEventSyncRepository userEventSyncRepository,
            UserRepository userRepository,
            CalendarColorGenerator colorGenerator,
            GoogleTokenService googleTokenService,
            GoogleEventMapper googleEventMapper,
            GoogleCalendarAdapter googleCalendarAdapter,
            @Value("${app.sync.delay-ms:100}") long delayMs
    ) {
        this.catalogLoader = catalogLoader;
        this.providerRegistry = providerRegistry;
        this.sportsEventFactory = sportsEventFactory;
        this.calendarRepository = calendarRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.eventRepository = eventRepository;
        this.userEventSyncRepository = userEventSyncRepository;
        this.userRepository = userRepository;
        this.colorGenerator = colorGenerator;
        this.googleTokenService = googleTokenService;
        this.googleEventMapper = googleEventMapper;
        this.googleCalendarAdapter = googleCalendarAdapter;
        this.delayMs = delayMs;
    }

    public record CatalogStatus(
            String key,
            String name,
            String team,
            String displayName,
            String seasonLabel,
            String category,
            String provider,
            String colorHex,
            boolean synced,
            String googleCalendarId
    ) {}

    public record SyncProgress(
            String fixtureKey,
            String stage,
            int processed,
            int total,
            int created,
            int updated,
            int skipped,
            int failed
    ) {}

    public record SyncReport(
            String fixtureKey,
            String fixtureName,
            String calendarId,
            String colorHex,
            int totalMatches,
            int created,
            int updated,
            int skipped,
            int failed,
            List<String> errors
    ) {}

    public record DeleteCalendarReport(
            String fixtureKey,
            String fixtureName,
            String deletedGoogleCalendarId,
            boolean deleted
    ) {}

    public List<CatalogStatus> listCatalogsForUser(User user) {
        Map<UUID, CalendarSubscription> subscriptionsByCalendarId = subscriptionRepository
                .findAllByUserId(user.getId())
                .stream()
                .collect(Collectors.toMap(CalendarSubscription::getCalendarId, Function.identity(), (a, b) -> a));

        return catalogLoader.findAll().stream()
                .map(catalog -> {
                    String title = catalog.resolvedTitle();
                    Optional<CalendarEntity> entity = calendarRepository
                            .findFirstByTypeAndExternalId(OFFICIAL_TYPE, catalog.key());
                    CalendarSubscription sub = entity
                            .map(c -> subscriptionsByCalendarId.get(c.getId()))
                            .orElse(null);
                    boolean synced = sub != null
                            && sub.isSyncToGoogle()
                            && sub.getGoogleCalendarId() != null
                            && !sub.getGoogleCalendarId().isBlank();
                    return new CatalogStatus(
                            catalog.key(),
                            catalog.name(),
                            catalog.team(),
                            title,
                            catalog.season(),
                            catalog.category(),
                            catalog.provider(),
                            colorGenerator.colorForName(title),
                            synced,
                            synced ? sub.getGoogleCalendarId() : null
                    );
                })
                .toList();
    }

    public SyncReport syncFixture(User user, String catalogKey) {
        return syncFixtureWithProgress(user, catalogKey, null);
    }

    public SyncReport syncFixtureWithProgress(User user, String catalogKey, Consumer<SyncProgress> onProgress) {
        CatalogDefinition catalog = catalogLoader.findByKey(catalogKey)
                .orElseThrow(() -> new IllegalArgumentException("Catálogo no encontrado: " + catalogKey));

        emitProgress(onProgress, new SyncProgress(catalog.key(), "fetching", 0, 0, 0, 0, 0, 0));
        CalendarEntity calendarEntity = refreshOfficialCatalogEvents(catalog);
        String accessToken = googleTokenService.getFreshAccessToken(user);
        CalendarSubscription subscription = ensureUserSubscription(user, calendarEntity, catalog.key(), accessToken);

        return syncSubscriptionToGoogle(
                accessToken, calendarEntity, subscription, catalog.eventIdPrefix(), catalog.key(), onProgress
        );
    }

    public List<SyncReport> syncAll(User user) {
        String accessToken = googleTokenService.getFreshAccessToken(user);
        List<SyncReport> reports = new ArrayList<>();
        for (CatalogDefinition catalog : catalogLoader.findAll()) {
            CalendarEntity calendarEntity = refreshOfficialCatalogEvents(catalog);
            CalendarSubscription subscription = ensureUserSubscription(user, calendarEntity, catalog.key(), accessToken);
            reports.add(syncSubscriptionToGoogle(accessToken, calendarEntity, subscription, catalog.eventIdPrefix(), catalog.key()));
        }
        return reports;
    }

    public int refreshAllOfficialCatalogsInDatabase() {
        int updatedCatalogs = 0;
        for (CatalogDefinition catalog : catalogLoader.findAll()) {
            try {
                refreshOfficialCatalogEvents(catalog);
                updatedCatalogs++;
            } catch (Exception e) {
                log.error("Error refrescando catálogo oficial {}: {}", catalog.key(), e.getMessage());
            }
        }
        return updatedCatalogs;
    }

    public CalendarEntity refreshOfficialCatalogEvents(CatalogDefinition catalog) {
        CalendarEntity calendarEntity = ensureOfficialCalendarEntity(catalog);
        AbstractSportsProvider provider = providerRegistry.getProvider(catalog.provider());
        List<SportsMatch> matches = provider.fetchMatches(catalog);

        for (SportsMatch match : matches) {
            SyncableEvent syncable = sportsEventFactory.fromMatch(catalog, match);
            EventEntity eventEntity = eventRepository
                    .findByCalendarIdAndExternalEventId(calendarEntity.getId(), syncable.externalId())
                    .orElseGet(EventEntity::new);

            eventEntity.setCalendarId(calendarEntity.getId());
            eventEntity.setExternalEventId(syncable.externalId());
            eventEntity.setTitle(syncable.title());
            eventEntity.setDescription(syncable.description());
            eventEntity.setLocation(syncable.location());
            eventEntity.setStartAt(syncable.startAtUtc());
            eventEntity.setEndAt(syncable.endAtUtc());

            Map<String, Object> metadata = new HashMap<>();
            if (syncable.reminderMinutes() != null) {
                metadata.put("reminderMinutes", syncable.reminderMinutes());
            }
            if (match.roundNumber() != null) {
                metadata.put("roundNumber", match.roundNumber());
            }
            if (match.group() != null) {
                metadata.put("group", match.group());
            }
            eventEntity.setMetadata(metadata);
            eventRepository.save(eventEntity);
        }

        return calendarEntity;
    }

    public void propagateAllActiveSubscriptions() {
        List<CalendarSubscription> subscriptions = subscriptionRepository.findAllBySyncToGoogleTrue();
        for (CalendarSubscription subscription : subscriptions) {
            if (subscription.getGoogleCalendarId() == null || subscription.getGoogleCalendarId().isBlank()) {
                continue;
            }
            try {
                Optional<User> userOpt = userRepository.findById(subscription.getUserId());
                Optional<CalendarEntity> calOpt = calendarRepository.findById(subscription.getCalendarId());
                if (userOpt.isEmpty() || calOpt.isEmpty()) {
                    continue;
                }
                CalendarEntity calendarEntity = calOpt.get();
                String prefix = resolvePrefix(calendarEntity);
                String key = calendarEntity.getExternalId() != null ? calendarEntity.getExternalId() : calendarEntity.getId().toString();
                String accessToken = googleTokenService.getFreshAccessToken(userOpt.get());
                syncSubscriptionToGoogle(accessToken, calendarEntity, subscription, prefix, key);
            } catch (Exception e) {
                log.warn("No se pudo propagar la suscripción {}: {}", subscription.getId(), e.getMessage());
            }
        }
    }

    public void propagateCalendarToSubscribers(CalendarEntity calendarEntity) {
        List<CalendarSubscription> subscriptions = subscriptionRepository
                .findAllByCalendarIdAndSyncToGoogleTrue(calendarEntity.getId());
        String prefix = resolvePrefix(calendarEntity);
        String key = calendarEntity.getExternalId() != null ? calendarEntity.getExternalId() : calendarEntity.getId().toString();

        for (CalendarSubscription subscription : subscriptions) {
            if (subscription.getGoogleCalendarId() == null || subscription.getGoogleCalendarId().isBlank()) {
                continue;
            }
            userRepository.findById(subscription.getUserId()).ifPresent(user -> {
                try {
                    String accessToken = googleTokenService.getFreshAccessToken(user);
                    syncSubscriptionToGoogle(accessToken, calendarEntity, subscription, prefix, key);
                } catch (Exception e) {
                    log.warn("Error propagando calendario {} al usuario {}: {}",
                            calendarEntity.getId(), user.getEmail(), e.getMessage());
                }
            });
        }
    }

    public void propagateEventDeletion(UUID eventId) {
        List<UserEventSync> syncs = userEventSyncRepository.findAllByEventId(eventId);
        for (UserEventSync sync : syncs) {
            subscriptionRepository.findById(sync.getSubscriptionId()).ifPresent(sub -> {
                if (!sub.isSyncToGoogle() || sub.getGoogleCalendarId() == null) {
                    return;
                }
                userRepository.findById(sub.getUserId()).ifPresent(user -> {
                    try {
                        String accessToken = googleTokenService.getFreshAccessToken(user);
                        googleCalendarAdapter.deleteEvent(accessToken, sub.getGoogleCalendarId(), sync.getGoogleEventId());
                    } catch (Exception e) {
                        log.warn("No se pudo eliminar evento {} en Google Calendar: {}", sync.getGoogleEventId(), e.getMessage());
                    }
                });
            });
        }
    }

    public CalendarSubscription ensureUserSubscription(
            User user,
            CalendarEntity calendarEntity,
            String tagKey,
            String accessToken
    ) {
        CalendarSubscription subscription = subscriptionRepository
                .findByUserIdAndCalendarId(user.getId(), calendarEntity.getId())
                .orElseGet(() -> {
                    CalendarSubscription created = new CalendarSubscription();
                    created.setUserId(user.getId());
                    created.setCalendarId(calendarEntity.getId());
                    created.setSyncToGoogle(true);
                    return created;
                });

        if (subscription.getGoogleCalendarId() == null || subscription.getGoogleCalendarId().isBlank()) {
            String tag = "(" + tagKey + ")";
            String existingGoogleCalendarId = findExistingAppCalendarId(accessToken, tag);
            String colorHex = colorGenerator.colorForName(calendarEntity.getTitle());
            String googleCalendarId;
            if (existingGoogleCalendarId != null) {
                googleCalendarId = existingGoogleCalendarId;
                googleCalendarAdapter.applyCalendarColor(accessToken, googleCalendarId, colorHex);
            } else {
                String description = "Calendario sincronizado automáticamente por Calendar Sync " + tag;
                googleCalendarId = googleCalendarAdapter.createSecondaryCalendar(
                        accessToken,
                        calendarEntity.getTitle(),
                        description,
                        colorHex
                );
            }
            subscription.setGoogleCalendarId(googleCalendarId);
            subscription.setSyncToGoogle(true);
            subscription = subscriptionRepository.save(subscription);
        }

        return subscription;
    }

    @Transactional
    public DeleteCalendarReport deleteSyncedCalendar(User user, String catalogKey) {
        CatalogDefinition catalog = catalogLoader.findByKey(catalogKey)
                .orElseThrow(() -> new IllegalArgumentException("Catálogo no encontrado: " + catalogKey));

        Optional<CalendarEntity> entityOpt = calendarRepository
                .findFirstByTypeAndExternalId(OFFICIAL_TYPE, catalog.key());
        if (entityOpt.isEmpty()) {
            return new DeleteCalendarReport(catalog.key(), catalog.resolvedTitle(), null, false);
        }

        Optional<CalendarSubscription> subOpt = subscriptionRepository
                .findByUserIdAndCalendarId(user.getId(), entityOpt.get().getId());
        if (subOpt.isEmpty()) {
            return new DeleteCalendarReport(catalog.key(), catalog.resolvedTitle(), null, false);
        }

        CalendarSubscription subscription = subOpt.get();
        String googleCalendarId = subscription.getGoogleCalendarId();
        if (googleCalendarId != null && !googleCalendarId.isBlank()) {
            String accessToken = googleTokenService.getFreshAccessToken(user);
            googleCalendarAdapter.deleteCalendar(accessToken, googleCalendarId);
        }

        subscriptionRepository.delete(subscription);
        return new DeleteCalendarReport(catalog.key(), catalog.resolvedTitle(), googleCalendarId, true);
    }

    public SyncReport syncSubscriptionToGoogle(
            String accessToken,
            CalendarEntity calendarEntity,
            CalendarSubscription subscription,
            String eventIdPrefix,
            String reportKey
    ) {
        return syncSubscriptionToGoogle(accessToken, calendarEntity, subscription, eventIdPrefix, reportKey, null);
    }

    public SyncReport syncSubscriptionToGoogle(
            String accessToken,
            CalendarEntity calendarEntity,
            CalendarSubscription subscription,
            String eventIdPrefix,
            String reportKey,
            Consumer<SyncProgress> onProgress
    ) {
        List<EventEntity> events = eventRepository.findAllByCalendarIdOrderByStartAtAsc(calendarEntity.getId());
        Map<UUID, UserEventSync> existingSyncs = userEventSyncRepository
                .findAllBySubscriptionId(subscription.getId())
                .stream()
                .collect(Collectors.toMap(UserEventSync::getEventId, Function.identity(), (a, b) -> a));

        int total = events.size();
        int processed = 0;
        int created = 0;
        int updated = 0;
        int skipped = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();

        emitProgress(onProgress, new SyncProgress(reportKey, "syncing", 0, total, 0, 0, 0, 0));

        for (EventEntity eventEntity : events) {
            SyncableEvent syncable = toSyncableEvent(eventEntity);
            String hash = computeEventHash(syncable);
            UserEventSync existing = existingSyncs.get(eventEntity.getId());

            if (existing != null && hash.equals(existing.getLastSyncedHash()) && "SYNCED".equals(existing.getStatus())) {
                skipped++;
                processed++;
                emitProgress(onProgress, new SyncProgress(reportKey, "syncing", processed, total, created, updated, skipped, failed));
                continue;
            }

            String googleEventId = existing != null
                    ? existing.getGoogleEventId()
                    : googleEventMapper.buildGoogleEventId(eventIdPrefix, syncable.externalId());
            Map<String, Object> body = googleEventMapper.toGoogleEventBody(googleEventId, syncable);

            try {
                GoogleCalendarAdapter.UpsertResult result = googleCalendarAdapter.upsertEvent(
                        accessToken,
                        subscription.getGoogleCalendarId(),
                        googleEventId,
                        body
                );
                if (result == GoogleCalendarAdapter.UpsertResult.CREATED) {
                    created++;
                } else {
                    updated++;
                }

                UserEventSync syncRecord = existing != null ? existing : new UserEventSync();
                syncRecord.setSubscriptionId(subscription.getId());
                syncRecord.setEventId(eventEntity.getId());
                syncRecord.setGoogleEventId(googleEventId);
                syncRecord.setLastSyncedHash(hash);
                syncRecord.setLastSyncedAt(Instant.now());
                syncRecord.setStatus("SYNCED");
                userEventSyncRepository.save(syncRecord);
            } catch (Exception e) {
                failed++;
                errors.add(String.format("Evento (%s): %s", syncable.title(), e.getMessage()));
            }

            processed++;
            emitProgress(onProgress, new SyncProgress(reportKey, "syncing", processed, total, created, updated, skipped, failed));

            if (delayMs > 0) {
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        return new SyncReport(
                reportKey,
                calendarEntity.getTitle(),
                subscription.getGoogleCalendarId(),
                colorGenerator.colorForName(calendarEntity.getTitle()),
                total,
                created,
                updated,
                skipped,
                failed,
                errors
        );
    }

    private void emitProgress(Consumer<SyncProgress> onProgress, SyncProgress progress) {
        if (onProgress != null) {
            onProgress.accept(progress);
        }
    }

    private SyncableEvent toSyncableEvent(EventEntity entity) {
        String extId = entity.getExternalEventId() != null && !entity.getExternalEventId().isBlank()
                ? entity.getExternalEventId()
                : entity.getId().toString().replace("-", "");
        Integer reminderMinutes = 30;
        if (entity.getMetadata() != null && entity.getMetadata().get("reminderMinutes") instanceof Number num) {
            reminderMinutes = num.intValue();
        }
        return new SyncableEvent(
                extId,
                entity.getTitle(),
                entity.getDescription(),
                entity.getLocation(),
                entity.getStartAt(),
                entity.getEndAt(),
                reminderMinutes
        );
    }

    private String computeEventHash(SyncableEvent event) {
        String payload = String.join("|",
                safe(event.title()),
                safe(event.description()),
                safe(event.location()),
                String.valueOf(event.startAtUtc()),
                String.valueOf(event.endAtUtc()),
                String.valueOf(event.reminderMinutes())
        );
        return colorGenerator.contentHash(payload);
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private String resolvePrefix(CalendarEntity calendarEntity) {
        if (OFFICIAL_TYPE.equals(calendarEntity.getType()) && calendarEntity.getExternalId() != null) {
            return catalogLoader.findByKey(calendarEntity.getExternalId())
                    .map(CatalogDefinition::eventIdPrefix)
                    .orElse("evt");
        }
        return "usr";
    }

    private CalendarEntity ensureOfficialCalendarEntity(CatalogDefinition catalog) {
        String title = catalog.resolvedTitle();
        return calendarRepository.findFirstByTypeAndExternalId(OFFICIAL_TYPE, catalog.key())
                .map(existing -> {
                    if (!title.equals(existing.getTitle())) {
                        existing.setTitle(title);
                        return calendarRepository.save(existing);
                    }
                    return existing;
                })
                .orElseGet(() -> {
                    CalendarEntity entity = new CalendarEntity();
                    entity.setTitle(title);
                    entity.setDescription("Catálogo oficial sincronizado desde " + catalog.provider());
                    entity.setType(OFFICIAL_TYPE);
                    entity.setCategory(catalog.category());
                    entity.setExternalSource(catalog.provider());
                    entity.setExternalId(catalog.key());
                    entity.setPublic(true);
                    return calendarRepository.save(entity);
                });
    }

    private String findExistingAppCalendarId(String accessToken, String tag) {
        try {
            return googleCalendarAdapter.listAppCalendars(accessToken).stream()
                    .filter(cal -> cal.description() != null && cal.description().contains(tag))
                    .map(GoogleCalendarAdapter.GoogleCalendarSummary::id)
                    .findFirst()
                    .orElse(null);
        } catch (Exception ignored) {
            return null;
        }
    }
}
