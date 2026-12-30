package com.calendarsync.sync;

import com.calendarsync.calendar.CalendarColorGenerator;
import com.calendarsync.calendar.CalendarEntity;
import com.calendarsync.calendar.CalendarRepository;
import com.calendarsync.calendar.CalendarSubscription;
import com.calendarsync.calendar.CalendarSubscriptionRepository;
import com.calendarsync.event.EventEntity;
import com.calendarsync.event.EventRepository;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SyncServiceTest {

    @Mock private CatalogLoader catalogLoader;
    @Mock private SportsProviderRegistry providerRegistry;
    @Mock private CalendarRepository calendarRepository;
    @Mock private CalendarSubscriptionRepository subscriptionRepository;
    @Mock private EventRepository eventRepository;
    @Mock private UserEventSyncRepository userEventSyncRepository;
    @Mock private UserRepository userRepository;
    @Mock private GoogleTokenService googleTokenService;
    @Mock private GoogleCalendarAdapter googleCalendarAdapter;

    private SyncService syncService;
    private User user;
    private CatalogDefinition catalog;
    private CalendarEntity calendarEntity;

    @BeforeEach
    void setUp() {
        syncService = new SyncService(
                catalogLoader,
                providerRegistry,
                new SportsEventFactory(),
                calendarRepository,
                subscriptionRepository,
                eventRepository,
                userEventSyncRepository,
                userRepository,
                new CalendarColorGenerator(),
                googleTokenService,
                new GoogleEventMapper(),
                googleCalendarAdapter,
                0L
        );

        user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setEmail("amigo@example.com");

        catalog = new CatalogDefinition(
                "laliga-barca", "LaLiga", "FC Barcelona", "FC Barcelona — LaLiga 26/27", "26/27", "FOOTBALL",
                "fixturedownload", "laliga", "primary",
                Map.of("url", "https://example.com"), Map.of()
        );

        calendarEntity = new CalendarEntity();
        ReflectionTestUtils.setField(calendarEntity, "id", UUID.randomUUID());
        calendarEntity.setTitle("FC Barcelona — LaLiga 26/27");
        calendarEntity.setType("OFFICIAL");
        calendarEntity.setExternalId("laliga-barca");
    }

    @Test
    void createsSecondaryCalendarWithHashColorAndPersistsEvents() {
        AbstractSportsProvider fakeProvider = new AbstractSportsProvider() {
            @Override
            public String providerKey() {
                return "fixturedownload";
            }

            @Override
            protected List<SportsMatch> fetchRawMatches(CatalogDefinition c) {
                return List.of(new SportsMatch(
                        1, 1, null, "FC Barcelona", "Real Madrid", null, null, "Camp Nou",
                        Instant.parse("2026-10-25T19:00:00Z")
                ));
            }
        };

        EventEntity savedEvent = new EventEntity();
        ReflectionTestUtils.setField(savedEvent, "id", UUID.randomUUID());
        savedEvent.setCalendarId(calendarEntity.getId());
        savedEvent.setExternalEventId("1");
        savedEvent.setTitle("LaLiga 26/27: FC Barcelona vs Real Madrid");
        savedEvent.setDescription("Jornada N° 1");
        savedEvent.setLocation("Camp Nou");
        savedEvent.setStartAt(Instant.parse("2026-10-25T19:00:00Z"));
        savedEvent.setEndAt(Instant.parse("2026-10-25T21:30:00Z"));

        when(catalogLoader.findByKey("laliga-barca")).thenReturn(Optional.of(catalog));
        when(calendarRepository.findFirstByTypeAndExternalId("OFFICIAL", "laliga-barca"))
                .thenReturn(Optional.of(calendarEntity));
        when(providerRegistry.getProvider("fixturedownload")).thenReturn(fakeProvider);
        when(eventRepository.findByCalendarIdAndExternalEventId(calendarEntity.getId(), "1"))
                .thenReturn(Optional.empty());
        when(eventRepository.save(any(EventEntity.class))).thenReturn(savedEvent);
        when(googleTokenService.getFreshAccessToken(user)).thenReturn("access-token-1");
        when(subscriptionRepository.findByUserIdAndCalendarId(user.getId(), calendarEntity.getId()))
                .thenReturn(Optional.empty());
        when(googleCalendarAdapter.listAppCalendars("access-token-1")).thenReturn(List.of());
        when(googleCalendarAdapter.createSecondaryCalendar(
                eq("access-token-1"), eq("FC Barcelona — LaLiga 26/27"), any(), matches("#[0-9a-f]{6}")))
                .thenReturn("user-secondary-cal-99@group.calendar.google.com");
        when(subscriptionRepository.save(any(CalendarSubscription.class))).thenAnswer(inv -> {
            CalendarSubscription sub = inv.getArgument(0);
            ReflectionTestUtils.setField(sub, "id", UUID.randomUUID());
            return sub;
        });
        when(eventRepository.findAllByCalendarIdOrderByStartAtAsc(calendarEntity.getId()))
                .thenReturn(List.of(savedEvent));
        when(userEventSyncRepository.findAllBySubscriptionId(any())).thenReturn(List.of());
        when(googleCalendarAdapter.upsertEvent(
                eq("access-token-1"),
                eq("user-secondary-cal-99@group.calendar.google.com"),
                eq("laliga1"),
                anyMap()
        )).thenReturn(GoogleCalendarAdapter.UpsertResult.CREATED);

        SyncService.SyncReport report = syncService.syncFixture(user, "laliga-barca");

        assertThat(report.calendarId()).isEqualTo("user-secondary-cal-99@group.calendar.google.com");
        assertThat(report.colorHex()).matches("#[0-9a-f]{6}");
        assertThat(report.created()).isEqualTo(1);
        assertThat(report.skipped()).isEqualTo(0);
        verify(userEventSyncRepository).save(any(UserEventSync.class));
    }

    @Test
    void deletesGoogleCalendarAndSubscriptionOnDelete() {
        CalendarSubscription sub = new CalendarSubscription();
        sub.setUserId(user.getId());
        sub.setCalendarId(calendarEntity.getId());
        sub.setGoogleCalendarId("user-secondary-cal-99@group.calendar.google.com");

        when(catalogLoader.findByKey("laliga-barca")).thenReturn(Optional.of(catalog));
        when(calendarRepository.findFirstByTypeAndExternalId("OFFICIAL", "laliga-barca"))
                .thenReturn(Optional.of(calendarEntity));
        when(subscriptionRepository.findByUserIdAndCalendarId(user.getId(), calendarEntity.getId()))
                .thenReturn(Optional.of(sub));
        when(googleTokenService.getFreshAccessToken(user)).thenReturn("access-token-1");

        SyncService.DeleteCalendarReport result = syncService.deleteSyncedCalendar(user, "laliga-barca");

        assertThat(result.deleted()).isTrue();
        assertThat(result.deletedGoogleCalendarId()).isEqualTo("user-secondary-cal-99@group.calendar.google.com");
        verify(googleCalendarAdapter).deleteCalendar("access-token-1", "user-secondary-cal-99@group.calendar.google.com");
        verify(subscriptionRepository).delete(sub);
    }

    @Test
    void reusesExistingAppCalendarInsteadOfDuplicating() {
        AbstractSportsProvider fakeProvider = new AbstractSportsProvider() {
            @Override
            public String providerKey() {
                return "fixturedownload";
            }

            @Override
            protected List<SportsMatch> fetchRawMatches(CatalogDefinition c) {
                return List.of();
            }
        };

        when(catalogLoader.findByKey("laliga-barca")).thenReturn(Optional.of(catalog));
        when(calendarRepository.findFirstByTypeAndExternalId("OFFICIAL", "laliga-barca"))
                .thenReturn(Optional.of(calendarEntity));
        when(providerRegistry.getProvider("fixturedownload")).thenReturn(fakeProvider);
        when(googleTokenService.getFreshAccessToken(user)).thenReturn("access-token-1");
        when(subscriptionRepository.findByUserIdAndCalendarId(user.getId(), calendarEntity.getId()))
                .thenReturn(Optional.empty());
        when(googleCalendarAdapter.listAppCalendars("access-token-1")).thenReturn(List.of(
                new GoogleCalendarAdapter.GoogleCalendarSummary(
                        "existing-app-cal@group.calendar.google.com",
                        "FC Barcelona — LaLiga 26/27",
                        "Calendario sincronizado automáticamente por Calendar Sync (laliga-barca)"
                )
        ));
        when(subscriptionRepository.save(any(CalendarSubscription.class))).thenAnswer(inv -> {
            CalendarSubscription sub = inv.getArgument(0);
            ReflectionTestUtils.setField(sub, "id", UUID.randomUUID());
            return sub;
        });
        when(eventRepository.findAllByCalendarIdOrderByStartAtAsc(calendarEntity.getId())).thenReturn(List.of());
        when(userEventSyncRepository.findAllBySubscriptionId(any())).thenReturn(List.of());

        SyncService.SyncReport report = syncService.syncFixture(user, "laliga-barca");

        assertThat(report.calendarId()).isEqualTo("existing-app-cal@group.calendar.google.com");
        verify(googleCalendarAdapter, never()).createSecondaryCalendar(any(), any(), any(), any());
        verify(googleCalendarAdapter).applyCalendarColor(eq("access-token-1"), eq("existing-app-cal@group.calendar.google.com"), matches("#[0-9a-f]{6}"));
    }
}
