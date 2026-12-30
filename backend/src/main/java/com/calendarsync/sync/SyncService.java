package com.calendarsync.sync;

import com.calendarsync.calendar.CalendarEntity;
import com.calendarsync.calendar.CalendarRepository;
import com.calendarsync.calendar.CalendarSubscription;
import com.calendarsync.calendar.CalendarSubscriptionRepository;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SyncService {

    private static final String OFFICIAL_TYPE = "OFFICIAL";

    private final CatalogLoader catalogLoader;
    private final SportsProviderRegistry providerRegistry;
    private final SportsEventFactory sportsEventFactory;
    private final CalendarRepository calendarRepository;
    private final CalendarSubscriptionRepository subscriptionRepository;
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
        this.googleTokenService = googleTokenService;
        this.googleEventMapper = googleEventMapper;
        this.googleCalendarAdapter = googleCalendarAdapter;
        this.delayMs = delayMs;
    }

    public record CatalogStatus(
            String key,
            String name,
            String seasonLabel,
            String category,
            String provider,
            boolean synced,
            String googleCalendarId
    ) {}

    public record SyncReport(
            String fixtureKey,
            String fixtureName,
            String calendarId,
            int totalMatches,
            int created,
            int updated,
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
                            catalog.season(),
                            catalog.category(),
                            catalog.provider(),
                            synced,
                            synced ? sub.getGoogleCalendarId() : null
                    );
                })
                .toList();
    }

    public SyncReport syncFixture(User user, String catalogKey) {
        CatalogDefinition catalog = catalogLoader.findByKey(catalogKey)
                .orElseThrow(() -> new IllegalArgumentException("Catálogo no encontrado: " + catalogKey));

        String accessToken = googleTokenService.getFreshAccessToken(user);
        String targetCalendarId = ensureUserGoogleCalendar(user, catalog, accessToken);

        return runSync(accessToken, catalog, targetCalendarId);
    }

    public List<SyncReport> syncAll(User user) {
        String accessToken = googleTokenService.getFreshAccessToken(user);
        List<SyncReport> reports = new ArrayList<>();
        for (CatalogDefinition catalog : catalogLoader.findAll()) {
            String targetCalendarId = ensureUserGoogleCalendar(user, catalog, accessToken);
            reports.add(runSync(accessToken, catalog, targetCalendarId));
        }
        return reports;
    }

    @Transactional
    public DeleteCalendarReport deleteSyncedCalendar(User user, String catalogKey) {
        CatalogDefinition catalog = catalogLoader.findByKey(catalogKey)
                .orElseThrow(() -> new IllegalArgumentException("Catálogo no encontrado: " + catalogKey));

        Optional<CalendarEntity> entityOpt = calendarRepository
                .findFirstByTypeAndExternalId(OFFICIAL_TYPE, catalog.key());
        if (entityOpt.isEmpty()) {
            return new DeleteCalendarReport(catalog.key(), catalog.name(), null, false);
        }

        Optional<CalendarSubscription> subOpt = subscriptionRepository
                .findByUserIdAndCalendarId(user.getId(), entityOpt.get().getId());
        if (subOpt.isEmpty()) {
            return new DeleteCalendarReport(catalog.key(), catalog.name(), null, false);
        }

        CalendarSubscription subscription = subOpt.get();
        String googleCalendarId = subscription.getGoogleCalendarId();
        if (googleCalendarId != null && !googleCalendarId.isBlank()) {
            String accessToken = googleTokenService.getFreshAccessToken(user);
            googleCalendarAdapter.deleteCalendar(accessToken, googleCalendarId);
        }

        subscriptionRepository.delete(subscription);
        return new DeleteCalendarReport(catalog.key(), catalog.name(), googleCalendarId, true);
    }

    private String ensureUserGoogleCalendar(User user, CatalogDefinition catalog, String accessToken) {
        CalendarEntity calendarEntity = ensureOfficialCalendarEntity(catalog);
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
            String tag = "(" + catalog.key() + ")";
            String existingGoogleCalendarId = findExistingAppCalendarId(accessToken, tag);
            String googleCalendarId;
            if (existingGoogleCalendarId != null) {
                googleCalendarId = existingGoogleCalendarId;
            } else {
                String title = buildCalendarTitle(catalog);
                String description = "Calendario sincronizado automáticamente por Calendar Sync " + tag;
                googleCalendarId = googleCalendarAdapter.createSecondaryCalendar(
                        accessToken,
                        title,
                        description
                );
            }
            subscription.setGoogleCalendarId(googleCalendarId);
            subscription.setSyncToGoogle(true);
            subscriptionRepository.save(subscription);
        }

        return subscription.getGoogleCalendarId();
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

    private CalendarEntity ensureOfficialCalendarEntity(CatalogDefinition catalog) {
        return calendarRepository.findFirstByTypeAndExternalId(OFFICIAL_TYPE, catalog.key())
                .orElseGet(() -> {
                    CalendarEntity entity = new CalendarEntity();
                    entity.setTitle(buildCalendarTitle(catalog));
                    entity.setDescription("Catálogo oficial sincronizado desde " + catalog.provider());
                    entity.setType(OFFICIAL_TYPE);
                    entity.setCategory(catalog.category());
                    entity.setExternalSource(catalog.provider());
                    entity.setExternalId(catalog.key());
                    entity.setPublic(true);
                    return calendarRepository.save(entity);
                });
    }

    private String buildCalendarTitle(CatalogDefinition catalog) {
        return (catalog.season() != null && !catalog.season().isBlank())
                ? catalog.name() + " " + catalog.season()
                : catalog.name();
    }

    private SyncReport runSync(String accessToken, CatalogDefinition catalog, String calendarId) {
        AbstractSportsProvider provider = providerRegistry.getProvider(catalog.provider());
        List<SportsMatch> matches = provider.fetchMatches(catalog);
        int created = 0;
        int updated = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();

        for (SportsMatch match : matches) {
            SyncableEvent syncableEvent = sportsEventFactory.fromMatch(catalog, match);
            String eventId = googleEventMapper.buildGoogleEventId(
                    catalog.eventIdPrefix(),
                    syncableEvent.externalId()
            );
            Map<String, Object> body = googleEventMapper.toGoogleEventBody(eventId, syncableEvent);

            try {
                GoogleCalendarAdapter.UpsertResult result =
                        googleCalendarAdapter.upsertEvent(accessToken, calendarId, eventId, body);
                if (result == GoogleCalendarAdapter.UpsertResult.CREATED) {
                    created++;
                } else {
                    updated++;
                }
            } catch (Exception e) {
                failed++;
                errors.add(String.format("Evento #%s (%s): %s",
                        syncableEvent.externalId(), syncableEvent.title(), e.getMessage()));
            }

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
                catalog.key(),
                catalog.name(),
                calendarId,
                matches.size(),
                created,
                updated,
                failed,
                errors
        );
    }
}
