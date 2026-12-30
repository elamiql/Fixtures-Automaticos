package com.calendarsync.calendar;

import com.calendarsync.event.EventEntity;
import com.calendarsync.event.EventRepository;
import com.calendarsync.integration.google.GoogleCalendarAdapter;
import com.calendarsync.integration.google.GoogleTokenService;
import com.calendarsync.sync.SyncService;
import com.calendarsync.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserCalendarServiceTest {

    @Mock private CalendarRepository calendarRepository;
    @Mock private EventRepository eventRepository;
    @Mock private CalendarShareRepository shareRepository;
    @Mock private CalendarSubscriptionRepository subscriptionRepository;
    @Mock private SyncService syncService;
    @Mock private GoogleTokenService googleTokenService;
    @Mock private GoogleCalendarAdapter googleCalendarAdapter;

    private UserCalendarService service;
    private User owner;
    private User otherUser;

    @BeforeEach
    void setUp() {
        service = new UserCalendarService(
                calendarRepository,
                eventRepository,
                shareRepository,
                subscriptionRepository,
                new CalendarColorGenerator(),
                syncService,
                googleTokenService,
                googleCalendarAdapter
        );

        owner = new User();
        ReflectionTestUtils.setField(owner, "id", UUID.randomUUID());

        otherUser = new User();
        ReflectionTestUtils.setField(otherUser, "id", UUID.randomUUID());
    }

    @Test
    void createsUserCalendarWithDeterministicColor() {
        when(calendarRepository.save(any(CalendarEntity.class))).thenAnswer(inv -> {
            CalendarEntity e = inv.getArgument(0);
            ReflectionTestUtils.setField(e, "id", UUID.randomUUID());
            return e;
        });

        UserCalendarService.CalendarDto dto = service.createCalendar(
                owner, "Estrenos Marvel 2026", "Películas y series", "movies", true
        );

        assertThat(dto.title()).isEqualTo("Estrenos Marvel 2026");
        assertThat(dto.type()).isEqualTo("USER");
        assertThat(dto.category()).isEqualTo("MOVIES");
        assertThat(dto.colorHex()).matches("#[0-9a-f]{6}");
        assertThat(dto.owner()).isTrue();
    }

    @Test
    void preventsNonOwnerFromUpdatingOrDeletingCalendar() {
        UUID calId = UUID.randomUUID();
        CalendarEntity entity = new CalendarEntity();
        ReflectionTestUtils.setField(entity, "id", calId);
        entity.setOwnerId(owner.getId());
        entity.setTitle("Mi calendario");

        when(calendarRepository.findById(calId)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.updateCalendar(otherUser, calId, "Hack", null, null, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No tienes permiso");

        assertThatThrownBy(() -> service.deleteCalendar(otherUser, calId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No tienes permiso");
    }

    @Test
    void generatesShareLinkForOwnedCalendar() {
        UUID calId = UUID.randomUUID();
        CalendarEntity entity = new CalendarEntity();
        ReflectionTestUtils.setField(entity, "id", calId);
        entity.setOwnerId(owner.getId());
        entity.setType("USER");

        when(calendarRepository.findById(calId)).thenReturn(Optional.of(entity));
        when(shareRepository.findFirstByCalendarIdAndInvitedEmailIsNull(calId)).thenReturn(Optional.empty());
        when(shareRepository.save(any(CalendarShare.class))).thenAnswer(inv -> inv.getArgument(0));

        UserCalendarService.ShareLinkDto share = service.getOrCreateShareLink(owner, calId);

        assertThat(share.calendarId()).isEqualTo(calId);
        assertThat(share.shareToken()).isNotNull();
        assertThat(share.sharePath()).startsWith("/share/");
    }

    @Test
    void listsConsolidatedEventsFromOwnedAndSubscribedCalendars() {
        UUID ownedCalId = UUID.randomUUID();
        CalendarEntity ownedCal = new CalendarEntity();
        ReflectionTestUtils.setField(ownedCal, "id", ownedCalId);
        ownedCal.setOwnerId(owner.getId());
        ownedCal.setTitle("Estrenos Cine");
        ownedCal.setType("USER");

        UUID officialCalId = UUID.randomUUID();
        CalendarEntity officialCal = new CalendarEntity();
        ReflectionTestUtils.setField(officialCal, "id", officialCalId);
        officialCal.setTitle("FC Barcelona — LaLiga 26/27");
        officialCal.setType("OFFICIAL");

        CalendarSubscription sub = new CalendarSubscription();
        sub.setUserId(owner.getId());
        sub.setCalendarId(officialCalId);

        EventEntity ev1 = new EventEntity();
        ReflectionTestUtils.setField(ev1, "id", UUID.randomUUID());
        ev1.setCalendarId(ownedCalId);
        ev1.setTitle("Estreno Película");
        ev1.setStartAt(Instant.parse("2026-08-10T20:00:00Z"));
        ev1.setEndAt(Instant.parse("2026-08-10T22:00:00Z"));

        EventEntity ev2 = new EventEntity();
        ReflectionTestUtils.setField(ev2, "id", UUID.randomUUID());
        ev2.setCalendarId(officialCalId);
        ev2.setTitle("LaLiga 26/27: FC Barcelona vs Sevilla");
        ev2.setStartAt(Instant.parse("2026-08-15T19:00:00Z"));
        ev2.setEndAt(Instant.parse("2026-08-15T21:30:00Z"));

        when(calendarRepository.findAllByOwnerIdOrderByCreatedAtDesc(owner.getId())).thenReturn(List.of(ownedCal));
        when(subscriptionRepository.findAllByUserId(owner.getId())).thenReturn(List.of(sub));
        when(calendarRepository.findAllById(List.of(officialCalId))).thenReturn(List.of(officialCal));
        when(eventRepository.findAllByCalendarIdInOrderByStartAtAsc(any())).thenReturn(List.of(ev1, ev2));

        List<UserCalendarService.ConsolidatedEventDto> result = service.listMyConsolidatedEvents(owner, null, null);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).calendarTitle()).isEqualTo("Estrenos Cine");
        assertThat(result.get(0).calendarColorHex()).matches("#[0-9a-f]{6}");
        assertThat(result.get(1).calendarTitle()).isEqualTo("FC Barcelona — LaLiga 26/27");
        assertThat(result.get(1).calendarType()).isEqualTo("OFFICIAL");
    }
}
