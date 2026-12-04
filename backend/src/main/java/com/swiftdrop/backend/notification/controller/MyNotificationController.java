package com.swiftdrop.backend.notification.controller;

import com.swiftdrop.backend.notification.dto.InAppNotificationResponse;
import com.swiftdrop.backend.notification.service.InAppNotificationService;
import com.swiftdrop.backend.shared.dto.PageResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The signed-in user's in-app notifications, for every role (customer, merchant, courier, admin/dispatcher).
 * Email and SMS messages are not listed here; they stay in the notification log for auditing.
 */
@RestController
@RequestMapping("/api/me/notifications")
@PreAuthorize("isAuthenticated()")
public class MyNotificationController {

    /** Roles that also see staff-wide messages (new parcels to assign, failed deliveries). */
    private static final Set<String> STAFF_AUTHORITIES = Set.of("ROLE_ADMIN", "ROLE_DISPATCHER");

    private final InAppNotificationService notifications;

    public MyNotificationController(InAppNotificationService notifications) {
        this.notifications = notifications;
    }

    /** GET /api/me/notifications?page=0&size=10 */
    @GetMapping
    public PageResponse<InAppNotificationResponse> list(@RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "10") int size,
                                                        Authentication authentication) {
        return notifications.list(userId(authentication), isStaff(authentication), page, size);
    }

    /** GET /api/me/notifications/count — UNREAD notifications, for the bell badge. */
    @GetMapping("/count")
    public Map<String, Long> count(Authentication authentication) {
        return Map.of("count", notifications.unreadCount(userId(authentication), isStaff(authentication)));
    }

    /**
     * POST /api/me/notifications/seen {"upToId": 42} — the user opened the bell or the notifications page: everything up
     * to that message is read. Without a body, everything is read.
     */
    @PostMapping("/seen")
    public ResponseEntity<Void> seen(@RequestBody(required = false) SeenRequest request, Authentication authentication) {
        UUID userId = userId(authentication);
        boolean staff = isStaff(authentication);
        Long upToId = request != null ? request.upToId() : null;
        try {
            notifications.markSeen(userId, staff, upToId);
        } catch (DataIntegrityViolationException firstSeenRaceInAnotherTab) {
            notifications.markSeen(userId, staff, upToId); // the other tab created the row: now it is an update
        }
        return ResponseEntity.noContent().build();
    }

    public record SeenRequest(Long upToId) {
    }

    private static UUID userId(Authentication authentication) {
        return UUID.fromString(((Jwt) authentication.getPrincipal()).getSubject());
    }

    private static boolean isStaff(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(STAFF_AUTHORITIES::contains);
    }
}
