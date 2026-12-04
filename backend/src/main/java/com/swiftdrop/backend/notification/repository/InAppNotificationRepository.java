package com.swiftdrop.backend.notification.repository;

import com.swiftdrop.backend.notification.entity.InAppNotification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface InAppNotificationRepository extends JpaRepository<InAppNotification, Long> {

    /** The user's own messages, plus the staff-wide ones when the user is staff; newest first. */
    @Query("SELECT n FROM InAppNotification n "
            + "WHERE n.recipientUserId = :userId OR (:staff = true AND n.audience = 'STAFF') "
            + "ORDER BY n.createdAt DESC, n.id DESC")
    Page<InAppNotification> findVisibleTo(@Param("userId") UUID userId, @Param("staff") boolean staff, Pageable pageable);

    @Query("SELECT COUNT(n) FROM InAppNotification n "
            + "WHERE n.recipientUserId = :userId OR (:staff = true AND n.audience = 'STAFF')")
    long countVisibleTo(@Param("userId") UUID userId, @Param("staff") boolean staff);

    /** Unread: visible messages newer than the user's "seen" marker. */
    @Query("SELECT COUNT(n) FROM InAppNotification n "
            + "WHERE (n.recipientUserId = :userId OR (:staff = true AND n.audience = 'STAFF')) AND n.id > :lastSeenId")
    long countVisibleAfter(@Param("userId") UUID userId, @Param("staff") boolean staff, @Param("lastSeenId") long lastSeenId);

    /** The newest message this user can see (null when there is none). */
    @Query("SELECT MAX(n.id) FROM InAppNotification n "
            + "WHERE n.recipientUserId = :userId OR (:staff = true AND n.audience = 'STAFF')")
    Long newestVisibleId(@Param("userId") UUID userId, @Param("staff") boolean staff);
}
