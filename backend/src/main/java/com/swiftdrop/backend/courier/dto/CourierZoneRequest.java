package com.swiftdrop.backend.courier.dto;

/** Moves a courier to a delivery zone (an id from GET /api/admin/zones); null makes them Unassigned. */
public record CourierZoneRequest(Long zoneId) { }
