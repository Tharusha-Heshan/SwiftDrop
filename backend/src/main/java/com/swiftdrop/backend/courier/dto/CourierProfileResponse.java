package com.swiftdrop.backend.courier.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.swiftdrop.backend.courier.entity.CourierProfile;
import com.swiftdrop.backend.dispatcher.ZoneDirectory;
import com.swiftdrop.backend.identity.entity.AppUser;

import java.util.UUID;

/**
 * Courier personnel profile information. {@code assignedZone} is the zone's name, or "Unassigned" when the courier
 * has no zone; {@code zoneId} and {@code zoneCode} are then null.
 */
public record CourierProfileResponse(
        UUID userId,
        String fullName,
        String email,
        String phoneNumber,
        String vehicleType,
        Long zoneId,
        String zoneCode,
        String assignedZone,
        @JsonProperty("isActive")
        boolean isActive,
        String avatarUrl
) {

    public static final String UNASSIGNED = "Unassigned";

    /** {@code zone} is the profile's zone (null when it has none). */
    public static CourierProfileResponse from(CourierProfile profile, AppUser user, String email,
                                              ZoneDirectory.Zone zone) {
        return new CourierProfileResponse(
                user.getId(),
                user.getName().orElse(null),
                email,
                profile != null ? profile.getPhoneNumber() : null,
                profile != null ? profile.getVehicleType() : null,
                zone != null ? zone.id() : null,
                zone != null ? zone.code() : null,
                profile == null ? null : zone != null ? zone.name() : UNASSIGNED,
                profile != null ? profile.isActive() : user.isActive(),
                user.getPictureUrl().orElse(null)
        );
    }
}
