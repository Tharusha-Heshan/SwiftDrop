package com.swiftdrop.backend.notification.repository;

import com.swiftdrop.backend.notification.entity.InAppNotificationSeen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InAppNotificationSeenRepository extends JpaRepository<InAppNotificationSeen, UUID> {
}
