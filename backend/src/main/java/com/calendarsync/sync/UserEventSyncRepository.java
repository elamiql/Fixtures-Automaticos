package com.calendarsync.sync;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserEventSyncRepository extends JpaRepository<UserEventSync, UUID> {
    List<UserEventSync> findAllBySubscriptionId(UUID subscriptionId);
    List<UserEventSync> findAllByEventId(UUID eventId);
    Optional<UserEventSync> findBySubscriptionIdAndEventId(UUID subscriptionId, UUID eventId);
}
