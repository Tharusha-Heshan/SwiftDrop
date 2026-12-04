package com.swiftdrop.backend.notification.service;

import com.swiftdrop.backend.dispatcher.entity.Courier;
import com.swiftdrop.backend.merchant.entity.Merchant;
import com.swiftdrop.backend.notification.dto.InAppNotificationResponse;
import com.swiftdrop.backend.notification.entity.InAppNotification;
import com.swiftdrop.backend.notification.entity.InAppNotificationSeen;
import com.swiftdrop.backend.notification.repository.InAppNotificationRepository;
import com.swiftdrop.backend.notification.repository.InAppNotificationSeenRepository;
import com.swiftdrop.backend.shared.dto.PageResponse;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * In-app notifications: writes the messages each user sees in their notification bell, and reads them back.
 *
 * <p>Writes run in their own transaction: a failed in-app message is logged and skipped, and never undoes
 * (or re-runs) the email/SMS work of the event listener that called it.
 */
@Service
public class InAppNotificationService {

    private static final Logger log = LoggerFactory.getLogger(InAppNotificationService.class);

    /** Largest page a caller may ask for: stops one request from loading a whole history at once. */
    static final int MAX_PAGE_SIZE = 50;

    private final InAppNotificationRepository notifications;
    private final InAppNotificationSeenRepository seen;
    private final EntityManager entityManager;

    public InAppNotificationService(InAppNotificationRepository notifications, InAppNotificationSeenRepository seen,
                                    EntityManager entityManager) {
        this.notifications = notifications;
        this.seen = seen;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public PageResponse<InAppNotificationResponse> list(UUID userId, boolean staff, int page, int size) {
        long lastSeenId = lastSeenId(userId);
        return PageResponse.from(
                notifications.findVisibleTo(userId, staff, PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE_SIZE))),
                n -> InAppNotificationResponse.from(n, lastSeenId));
    }

    /** Unread notifications: the number on the bell badge. */
    @Transactional(readOnly = true)
    public long unreadCount(UUID userId, boolean staff) {
        return notifications.countVisibleAfter(userId, staff, lastSeenId(userId));
    }

    /**
     * Marks the user's notifications as read up to {@code upToId} (the newest one their screen showed), or all of
     * them when it is null. Never beyond the newest message they can see, and never backwards.
     */
    @Transactional
    public void markSeen(UUID userId, boolean staff, Long upToId) {
        Long newest = notifications.newestVisibleId(userId, staff);
        if (newest == null) return;
        long target = upToId == null ? newest : Math.min(upToId, newest);
        InAppNotificationSeen marker = seen.findById(userId).orElseGet(() -> new InAppNotificationSeen(userId));
        marker.advanceTo(target);
        seen.saveAndFlush(marker);
    }

    private long lastSeenId(UUID userId) {
        return seen.findById(userId).map(InAppNotificationSeen::getLastSeenId).orElse(0L);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyUser(UUID userId, Long deliveryId, String trackingNumber, String eventType, String title, String message) {
        if (userId == null) return;
        save(InAppNotification.forUser(userId, deliveryId, trackingNumber, eventType, title, message));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyStaff(Long deliveryId, String trackingNumber, String eventType, String title, String message) {
        save(InAppNotification.forStaff(deliveryId, trackingNumber, eventType, title, message));
    }

    /** To the merchant account that owns the delivery (nothing when there is no such merchant). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyMerchant(Long merchantId, Long deliveryId, String trackingNumber, String eventType, String title, String message) {
        if (merchantId == null) return;
        Merchant merchant = entityManager.find(Merchant.class, merchantId);
        if (merchant == null || merchant.getOwner() == null) return;
        save(InAppNotification.forUser(merchant.getOwner().getId(), deliveryId, trackingNumber, eventType, title, message));
    }

    /** To the courier's own account (nothing when the courier is unknown). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyCourier(Long courierId, Long deliveryId, String trackingNumber, String eventType, String title, String message) {
        if (courierId == null) return;
        Courier courier = entityManager.find(Courier.class, courierId);
        if (courier == null || courier.getUser() == null) return;
        save(InAppNotification.forUser(courier.getUser().getId(), deliveryId, trackingNumber, eventType, title, message));
    }

    private void save(InAppNotification notification) {
        try {
            notifications.save(notification);
        } catch (RuntimeException ex) {
            log.warn("Could not save in-app notification '{}': {}", notification.getTitle(), ex.getMessage());
        }
    }
}
