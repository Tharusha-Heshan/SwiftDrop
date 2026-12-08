package com.swiftdrop.backend.notification.service;

import com.swiftdrop.backend.customer.entity.AddressType;
import com.swiftdrop.backend.customer.entity.Customer;
import com.swiftdrop.backend.merchant.entity.Merchant;
import jakarta.persistence.EntityManager;
import com.swiftdrop.backend.customer.entity.Delivery;
import com.swiftdrop.backend.customer.entity.DeliveryAddress;
import com.swiftdrop.backend.customer.entity.DeliveryType;
import com.swiftdrop.backend.customer.entity.Parcel;
import com.swiftdrop.backend.customer.repository.CustomerDeliveryRepository;
import com.swiftdrop.backend.identity.entity.AppUser;
import com.swiftdrop.backend.identity.service.UserDirectory;
import com.swiftdrop.backend.notification.event.CourierAssignedEvent;
import com.swiftdrop.backend.notification.repository.NotificationLogRepository;
import com.swiftdrop.backend.notification.repository.NotificationTemplateRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** An admin assigns a courier: the courier gets an email and an SMS with what they need to do the job. */
@ExtendWith(MockitoExtension.class)
class CourierAssignmentMessagesTest {

    @Mock EmailSender emailSender;
    @Mock SmsSender smsSender;
    @Mock NotificationTemplateRepository templates;
    @Mock NotificationLogRepository logs;
    @Mock WebhookDispatcherService webhooks;
    @Mock CustomerDeliveryRepository deliveries;
    @Mock UserDirectory directory;

    private NotificationEventListener listener() {
        return new NotificationEventListener(emailSender, smsSender, new TemplateRenderer(), templates, logs, webhooks,
                new ObjectMapper(), deliveries, new TrackingLinks("http://localhost:5173"), null, directory);
    }

    private Delivery delivery(AppUser courier) {
        Delivery delivery = new Delivery(3L, "SD-900", "tok", DeliveryType.EXPRESS);
        delivery.setAddress(new DeliveryAddress(AddressType.PICKUP, "Kandy Crafts", "0771111111",
                "12 Temple Rd", "Kandy", "Kandy", null));
        delivery.setAddress(new DeliveryAddress(AddressType.DESTINATION, "Nimali Perera", "0772222222",
                "45 Galle Rd", "Colombo 03", "Colombo", "00300"));
        delivery.addParcel(new Parcel("Vase", new BigDecimal("1.5"), BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN));
        delivery.addParcel(new Parcel("Mask", new BigDecimal("0.5"), BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN));
        delivery.setSpecialInstructions("Fragile, handle with care");
        delivery.assignCourier(courier);
        return delivery;
    }

    private static CourierAssignedEvent event() {
        return new CourierAssignedEvent(9L, "SD-900", 4L, "Sunil", "0773333333", null, null, null,
                "Colombo 03, 45 Galle Rd", Instant.now());
    }

    @Test
    void theCourierGetsAnEmailAndAnSmsWithTheJobDetails() {
        UUID courierUserId = UUID.randomUUID();
        AppUser courier = mock(AppUser.class);
        when(courier.getId()).thenReturn(courierUserId);
        when(deliveries.findById(9L)).thenReturn(Optional.of(delivery(courier)));
        when(directory.email(courierUserId)).thenReturn(Optional.of("sunil@example.com"));

        listener().handleCourierAssigned(event());

        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq("sunil@example.com"), subject.capture(), body.capture());
        assertThat(subject.getValue()).contains("SD-900").contains("assigned to you");
        assertThat(body.getValue()).contains("Sunil", "12 Temple Rd, Kandy, Kandy", "Kandy Crafts (0771111111)",
                "45 Galle Rd, Colombo 03, Colombo, 00300", "Nimali Perera (0772222222)", "2 parcels, 2 kg",
                "Fragile, handle with care", "EXPRESS", "/courier/dashboard");

        ArgumentCaptor<String> sms = ArgumentCaptor.forClass(String.class);
        verify(smsSender).send(eq("0773333333"), sms.capture());
        assertThat(sms.getValue()).isEqualTo("SwiftDrop: New delivery #SD-900 assigned to you (EXPRESS)."
                + " PICKUP: 12 Temple Rd, Kandy, Kandy - Kandy Crafts (0771111111)."
                + " DROP-OFF: 45 Galle Rd, Colombo 03, Colombo, 00300 - Nimali Perera (0772222222)."
                + " 2 parcels, 2 kg. Note: Fragile, handle with care");
    }

    @Test
    void theRecipientHearsWhichCourierIsBringingTheirParcel() {
        AppUser courier = mock(AppUser.class);
        when(courier.getId()).thenReturn(UUID.randomUUID());
        Delivery delivery = delivery(courier);
        delivery.setRecipientEmail("nimali@example.com");
        when(deliveries.findById(9L)).thenReturn(Optional.of(delivery));
        when(directory.email(courier.getId())).thenReturn(Optional.empty());

        listener().handleCourierAssigned(event());

        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq("nimali@example.com"), subject.capture(), body.capture());
        assertThat(subject.getValue()).contains("courier has been assigned to your parcel #SD-900");
        assertThat(body.getValue()).contains("Nimali Perera", "Sunil", "SD-900");

        ArgumentCaptor<String> sms = ArgumentCaptor.forClass(String.class);
        verify(smsSender).send(eq("0772222222"), sms.capture());
        assertThat(sms.getValue()).startsWith("SwiftDrop: Courier Sunil has been assigned to your parcel #SD-900");
    }

    @Test
    void theMerchantWhoBookedItGetsAnEmailAndAnSms() {
        AppUser courier = mock(AppUser.class);
        when(courier.getId()).thenReturn(UUID.randomUUID());
        Delivery delivery = delivery(courier);
        delivery.setMerchantId(3L);
        when(deliveries.findById(9L)).thenReturn(Optional.of(delivery));
        when(directory.email(courier.getId())).thenReturn(Optional.empty());
        Merchant merchant = mock(Merchant.class);
        when(merchant.getBusinessName()).thenReturn("Kandy Crafts");
        when(merchant.getBusinessEmail()).thenReturn("shop@example.com");
        when(merchant.getContactNumber()).thenReturn("0770000001");
        EntityManager em = mock(EntityManager.class);
        when(em.find(Merchant.class, 3L)).thenReturn(merchant);
        NotificationEventListener listener = listener();
        listener.setEntityManager(em);

        listener.handleCourierAssigned(event());

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq("shop@example.com"), eq("SwiftDrop: Courier Assigned for #SD-900"), body.capture());
        assertThat(body.getValue()).contains("Kandy Crafts", "Sunil", "SD-900");
        ArgumentCaptor<String> sms = ArgumentCaptor.forClass(String.class);
        verify(smsSender).send(eq("0770000001"), sms.capture());
        assertThat(sms.getValue()).startsWith("SwiftDrop: Courier Sunil has been assigned to collect parcel #SD-900");
    }

    @Test
    void theCustomerWhoBookedItGetsAnEmailAndAnSms() {
        AppUser courier = mock(AppUser.class);
        when(courier.getId()).thenReturn(UUID.randomUUID());
        Customer customer = new Customer(mock(AppUser.class), "Kamal", "Silva", "kamal@example.com", "0771234567");
        Delivery delivery = new Delivery(customer, "SD-900", "tok", DeliveryType.STANDARD);
        delivery.setAddress(new DeliveryAddress(AddressType.DESTINATION, "Nimali Perera", "0772222222",
                "45 Galle Rd", "Colombo 03", "Colombo", "00300"));
        delivery.assignCourier(courier);
        when(deliveries.findById(9L)).thenReturn(Optional.of(delivery));
        when(directory.email(courier.getId())).thenReturn(Optional.empty());

        listener().handleCourierAssigned(event());

        verify(emailSender).send(eq("kamal@example.com"), eq("SwiftDrop: Courier Assigned for #SD-900"), anyString());
        verify(smsSender).send(eq("0771234567"), anyString());
        verify(smsSender).send(eq("0772222222"), anyString());
    }

    @Test
    void noEmailWhenTheCourierHasNoEmailAddressButTheSmsStillGoes() {
        AppUser courier = mock(AppUser.class);
        when(courier.getId()).thenReturn(UUID.randomUUID());
        when(deliveries.findById(9L)).thenReturn(Optional.of(delivery(courier)));
        when(directory.email(courier.getId())).thenReturn(Optional.empty());

        listener().handleCourierAssigned(event());

        verify(emailSender, never()).send(eq("sunil@example.com"), anyString(), anyString());
        verify(smsSender).send(eq("0773333333"), anyString());
    }
}
