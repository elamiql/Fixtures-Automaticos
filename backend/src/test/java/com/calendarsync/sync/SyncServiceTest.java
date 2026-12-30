package com.calendarsync.sync;

import com.calendarsync.calendar.CalendarEntity;
import com.calendarsync.calendar.CalendarRepository;
import com.calendarsync.calendar.CalendarSubscription;
import com.calendarsync.calendar.CalendarSubscriptionRepository;
import com.calendarsync.integration.google.GoogleCalendarAdapter;
import com.calendarsync.integration.google.GoogleEventMapper;
import com.calendarsync.integration.google.GoogleTokenService;
import com.calendarsync.integration.sports.AbstractSportsProvider;
import com.calendarsync.integration.sports.CatalogDefinition;
import com.calendarsync.integration.sports.SportsEventFactory;
import com.calendarsync.integration.sports.SportsMatch;
import com.calendarsync.integration.sports.SportsProviderRegistry;
import com.calendarsync.user.User;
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
                googleTokenService,
                new GoogleEventMapper(),
                googleCalendarAdapter,
                0L
        );

        user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setEmail("amigo@example.com");

        catalog = new CatalogDefinition(
                "laliga-barca", "LaLiga", "2026", "FOOTBALL",
                "fixturedownload", "laliga", "primary",
                Map.of("url", "https://example.com"), Map.of()
        );

        calendarEntity = new CalendarEntity();
        ReflectionTestUtils.setField(calendarEntity, "id", UUID.randomUUID());
        calendarEntity.setType("OFFICIAL");
        calendarEntity.setExternalId("laliga-barca");
    }

    @Test
    void createsSecondaryCalendarAutomaticallyOnFirstSync() {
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

        when(catalogLoader.findByKey("laliga-barca")).thenReturn(Optional.of(catalog));
        when(googleTokenService.getFreshAccessToken(user)).thenReturn("access-token-1");
        when(calendarRepository.findFirstByTypeAndExternalId("OFFICIAL", "laliga-barca"))
                .thenReturn(Optional.of(calendarEntity));
        when(subscriptionRepository.findByUserIdAndCalendarId(user.getId(), calendarEntity.getId()))
                .thenReturn(Optional.empty());
        when(googleCalendarAdapter.listAppCalendars("access-token-1")).thenReturn(List.of());
        when(googleCalendarAdapter.createSecondaryCalendar(eq("access-token-1"), eq("LaLiga 2026"), any()))
                .thenReturn("user-secondary-cal-99@group.calendar.google.com");
        when(providerRegistry.getProvider("fixturedownload")).thenReturn(fakeProvider);
        when(googleCalendarAdapter.upsertEvent(
                eq("access-token-1"),
                eq("user-secondary-cal-99@group.calendar.google.com"),
                eq("laliga1"),
                anyMap()
        )).thenReturn(GoogleCalendarAdapter.UpsertResult.CREATED);

        SyncService.SyncReport report = syncService.syncFixture(user, "laliga-barca");

        assertThat(report.calendarId()).isEqualTo("user-secondary-cal-99@group.calendar.google.com");
        assertThat(report.created()).isEqualTo(1);
        assertThat(report.failed()).isEqualTo(0);
        verify(subscriptionRepository).save(any(CalendarSubscription.class));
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
        when(googleTokenService.getFreshAccessToken(user)).thenReturn("access-token-1");
        when(calendarRepository.findFirstByTypeAndExternalId("OFFICIAL", "laliga-barca"))
                .thenReturn(Optional.of(calendarEntity));
        when(subscriptionRepository.findByUserIdAndCalendarId(user.getId(), calendarEntity.getId()))
                .thenReturn(Optional.empty());
        when(googleCalendarAdapter.listAppCalendars("access-token-1")).thenReturn(List.of(
                new GoogleCalendarAdapter.GoogleCalendarSummary(
                        "existing-app-cal@group.calendar.google.com",
                        "LaLiga 2026",
                        "Calendario sincronizado automáticamente por Calendar Sync (laliga-barca)"
                )
        ));
        when(providerRegistry.getProvider("fixturedownload")).thenReturn(fakeProvider);

        SyncService.SyncReport report = syncService.syncFixture(user, "laliga-barca");

        assertThat(report.calendarId()).isEqualTo("existing-app-cal@group.calendar.google.com");
        verify(googleCalendarAdapter, never()).createSecondaryCalendar(any(), any(), any());
        verify(subscriptionRepository).save(any(CalendarSubscription.class));
    }
}
