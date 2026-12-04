package com.swiftdrop.backend.notification.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * A message shown inside SwiftDrop (notification bell and notification page). It goes either to one user
 * or, with {@link #AUDIENCE_STAFF}, to every admin/dispatcher.
 */
@Entity
@Table(name = "in_app_notification")
public class InAppNotification {

    /** Audience value for messages every staff user (admin or dispatcher) sees. */
    public static final String AUDIENCE_STAFF = "STAFF";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "in_app_notification_id")
    private Long id;

    @Column(name = "recipient_user_id")
    private UUID recipientUserId;

    @Column(name = "audience", length = 20)
    private String audience;

    @Column(name = "delivery_id")
    private Long deliveryId;

    @Column(name = "tracking_number", length = 30)
    private String trackingNumber;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "message", nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InAppNotification() {
    }

    private InAppNotification(UUID recipientUserId, String audience, Long deliveryId, String trackingNumber,
                              String eventType, String title, String message) {
        this.recipientUserId = recipientUserId;
        this.audience = audience;
        this.deliveryId = deliveryId;
        this.trackingNumber = trackingNumber;
        this.eventType = eventType;
        this.title = title;
        this.message = message;
        this.createdAt = Instant.now();
    }

    public static InAppNotification forUser(UUID userId, Long deliveryId, String trackingNumber,
                                            String eventType, String title, String message) {
        return new InAppNotification(userId, null, deliveryId, trackingNumber, eventType, title, message);
    }

    public static InAppNotification forStaff(Long deliveryId, String trackingNumber,
                                             String eventType, String title, String message) {
        return new InAppNotification(null, AUDIENCE_STAFF, deliveryId, trackingNumber, eventType, title, message);
    }

    public Long getId() { return id; }
    public UUID getRecipientUserId() { return recipientUserId; }
    public String getAudience() { return audience; }
    public Long getDeliveryId() { return deliveryId; }
    public String getTrackingNumber() { return trackingNumber; }
    public String getEventType() { return eventType; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}
