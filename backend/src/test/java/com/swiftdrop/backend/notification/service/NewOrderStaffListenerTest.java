package com.swiftdrop.backend.notification.service;

import com.swiftdrop.backend.customer.entity.Customer;
import com.swiftdrop.backend.customer.entity.Delivery;
import com.swiftdrop.backend.customer.service.CustomerDeliveryBooked;
import com.swiftdrop.backend.merchant.entity.Merchant;
import com.swiftdrop.backend.merchant.event.MerchantDeliveryBooked;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A new customer or merchant order becomes one staff-wide in-app notification (seen by every admin). */
@ExtendWith(MockitoExtension.class)
class NewOrderStaffListenerTest {

    @Mock EntityManager entities;
    @Mock InAppNotificationService inApp;
    @InjectMocks NewOrderStaffListener listener;

    @Test
    void customerOrderNotifiesStaff() {
        Delivery delivery = mock(Delivery.class);
        Customer customer = mock(Customer.class);
        when(delivery.getId()).thenReturn(7L);
        when(delivery.getCustomer()).thenReturn(customer);
        when(customer.getFullName()).thenReturn("Nimali Perera");
        when(entities.find(Delivery.class, 7L)).thenReturn(delivery);

        listener.on(new CustomerDeliveryBooked(7L, "SD-100"));

        verify(inApp).notifyStaff(7L, "SD-100", "ORDER_PLACED", "New order placed",
                "Nimali Perera placed order SD-100. It is waiting for the customer's confirmation.");
    }

    @Test
    void merchantOrderNotifiesStaffWithTheBusinessName() {
        Delivery delivery = mock(Delivery.class);
        Merchant merchant = mock(Merchant.class);
        when(delivery.getId()).thenReturn(8L);
        when(merchant.getBusinessName()).thenReturn("Kandy Crafts");
        when(entities.find(Delivery.class, 8L)).thenReturn(delivery);
        when(entities.find(Merchant.class, 3L)).thenReturn(merchant);

        listener.on(new MerchantDeliveryBooked(8L, 3L, "SD-200"));

        verify(inApp).notifyStaff(8L, "SD-200", "ORDER_PLACED", "New order placed",
                "Merchant Kandy Crafts placed order SD-200.");
    }

    @Test
    void stillNotifiesWhenTheDeliveryIsGone() {
        listener.on(new MerchantDeliveryBooked(9L, null, "SD-300"));

        verify(inApp).notifyStaff(isNull(), org.mockito.ArgumentMatchers.eq("SD-300"),
                org.mockito.ArgumentMatchers.eq("ORDER_PLACED"), org.mockito.ArgumentMatchers.eq("New order placed"),
                org.mockito.ArgumentMatchers.eq("A merchant placed order SD-300."));
    }
}
