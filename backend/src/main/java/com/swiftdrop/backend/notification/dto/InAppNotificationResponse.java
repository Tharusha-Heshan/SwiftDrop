package com.swiftdrop.backend.notification.dto;

import com.swiftdrop.backend.notification.entity.InAppNotification;

import java.time.Instant;

public record InAppNotificationResponse(
        Long id,
        Long deliveryId,
        String trackingNumber,
        String eventType,
        String title,
        String message,
        Instant createdAt,
        boolean read
) {
    /** {@code lastSeenId}: the user's "seen" marker; anything newer is unread. */
    public static InAppNotificationResponse from(InAppNotification n, long lastSeenId) {
        return new InAppNotificationResponse(n.getId(), n.getDeliveryId(), n.getTrackingNumber(),
                n.getEventType(), n.getTitle(), n.getMessage(), n.getCreatedAt(), n.getId() <= lastSeenId);
    }
}
