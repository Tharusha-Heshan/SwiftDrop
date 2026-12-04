package com.swiftdrop.backend.notification.service;

import com.swiftdrop.backend.customer.entity.Delivery;
import com.swiftdrop.backend.customer.service.CustomerDeliveryBooked;
import com.swiftdrop.backend.merchant.entity.Merchant;
import com.swiftdrop.backend.merchant.event.MerchantDeliveryBooked;
import jakarta.persistence.EntityManager;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Tells every admin/dispatcher (in-app, staff-wide) when a customer or a merchant places a new order.
 * Runs after the booking commits, through the event outbox: it does not need RabbitMQ, and an event that was not
 * handled yet (e.g. after a crash) is sent again.
 */
@Component
class NewOrderStaffListener {

    static final String EVENT_TYPE = "ORDER_PLACED";
    static final String TITLE = "New order placed";

    private final EntityManager entities;
    private final InAppNotificationService inApp;

    NewOrderStaffListener(EntityManager entities, InAppNotificationService inApp) {
        this.entities = entities;
        this.inApp = inApp;
    }

    @ApplicationModuleListener
    void on(CustomerDeliveryBooked event) {
        Delivery delivery = entities.find(Delivery.class, event.deliveryId());
        String who = "A customer";
        if (delivery != null && delivery.getCustomer() != null && hasText(delivery.getCustomer().getFullName())) {
            who = delivery.getCustomer().getFullName().trim();
        }
        inApp.notifyStaff(delivery != null ? delivery.getId() : null, event.trackingNumber(), EVENT_TYPE, TITLE,
                who + " placed order " + event.trackingNumber() + ". It is waiting for the customer's confirmation.");
    }

    @ApplicationModuleListener
    void on(MerchantDeliveryBooked event) {
        Delivery delivery = entities.find(Delivery.class, event.deliveryId());
        Merchant merchant = event.merchantId() != null ? entities.find(Merchant.class, event.merchantId()) : null;
        String who = merchant != null && hasText(merchant.getBusinessName())
                ? "Merchant " + merchant.getBusinessName().trim()
                : "A merchant";
        inApp.notifyStaff(delivery != null ? delivery.getId() : null, event.trackingNumber(), EVENT_TYPE, TITLE,
                who + " placed order " + event.trackingNumber() + ".");
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
