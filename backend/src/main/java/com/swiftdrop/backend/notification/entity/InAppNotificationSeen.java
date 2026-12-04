package com.swiftdrop.backend.notification.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** How far a user has read their in-app notifications: everything with an id up to {@code lastSeenId} is read. */
@Entity
@Table(name = "in_app_notification_seen")
public class InAppNotificationSeen {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "last_seen_id", nullable = false)
    private long lastSeenId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InAppNotificationSeen() {
    }

    public InAppNotificationSeen(UUID userId) {
        this.userId = userId;
        this.updatedAt = Instant.now();
    }

    /** Moves the marker forward only: an older "seen" request (another tab) never makes messages unread again. */
    public void advanceTo(long notificationId) {
        if (notificationId > lastSeenId) {
            lastSeenId = notificationId;
            updatedAt = Instant.now();
        }
    }

    public UUID getUserId() { return userId; }
    public long getLastSeenId() { return lastSeenId; }
    public Instant getUpdatedAt() { return updatedAt; }
}
