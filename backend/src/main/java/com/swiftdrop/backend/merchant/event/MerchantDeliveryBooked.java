package com.swiftdrop.backend.merchant.event;

import org.springframework.modulith.NamedInterface;

/**
 * Event: "a merchant placed a new order" (portal, bulk upload or Merchant API; status PENDING). Published by merchant
 * after the booking is saved; any module may listen (notification tells admins).
 */
@NamedInterface("events")
public record MerchantDeliveryBooked(Long deliveryId, Long merchantId, String trackingNumber) {
}
