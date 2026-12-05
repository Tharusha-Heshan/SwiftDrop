package com.swiftdrop.backend.dispatcher;

import java.util.Map;
import java.util.Optional;

/**
 * Read-only look-up of delivery zones for other modules (the courier module ties each courier to one zone).
 * Part of the dispatcher module's front door; zones are still created and edited only on the admin's Delivery Zones
 * page (/api/admin/zones).
 */
public interface ZoneDirectory {

    /** The zone with this id, if there is one. */
    Optional<Zone> find(Long zoneId);

    /** Every zone, by id. There are at most 25 (one per district), so callers may load them all. */
    Map<Long, Zone> all();

    /** A zone as other modules see it. */
    record Zone(Long id, String name, String code, boolean active) { }
}
