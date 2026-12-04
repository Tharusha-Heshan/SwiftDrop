package com.swiftdrop.backend.customer.service;

/**
 * Event: "a customer placed a new order" (status PENDING). Published by customer after the booking is saved; any
 * module may listen (notification tells admins). Customer does not know who listens.
 */
@org.springframework.modulith.NamedInterface("events")
public record CustomerDeliveryBooked(Long deliveryId, String trackingNumber) { }
