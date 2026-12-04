package com.swiftdrop.backend.notification.controller;

import com.swiftdrop.backend.notification.entity.InAppNotification;
import com.swiftdrop.backend.notification.repository.InAppNotificationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import com.jayway.jsonpath.JsonPath;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NotificationApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InAppNotificationRepository notifications;

    private final UUID userId = UUID.randomUUID();

    private static RequestPostProcessor user(UUID userId, String role) {
        return jwt().jwt(token -> token.subject(userId.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void newUserHasNoNotifications() throws Exception {
        mockMvc.perform(get("/api/me/notifications").with(user(userId, "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10));

        mockMvc.perform(get("/api/me/notifications/count").with(user(userId, "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void everyRoleSeesItsOwnInAppNotificationsOnly() throws Exception {
        UUID someoneElse = UUID.randomUUID();
        notifications.save(InAppNotification.forUser(userId, null, "SD-1", "COURIER_ASSIGNED", "New delivery assigned", "Parcel SD-1 was assigned to you."));
        notifications.save(InAppNotification.forUser(someoneElse, null, "SD-2", "DELIVERED", "Parcel delivered", "Parcel SD-2 was delivered."));

        for (String role : new String[] {"CUSTOMER", "MERCHANT", "COURIER"}) {
            mockMvc.perform(get("/api/me/notifications").with(user(userId, role)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].title").value("New delivery assigned"))
                    .andExpect(jsonPath("$.content[0].trackingNumber").value("SD-1"))
                    .andExpect(jsonPath("$.content[0].channel").doesNotExist());
        }
    }

    @Test
    void staffAlsoSeeStaffWideNotifications() throws Exception {
        // Other tests' bookings leave real staff rows behind, so compare with what is already there
        long adminBefore = unread(userId, "ADMIN");
        long customerBefore = unread(userId, "CUSTOMER");
        notifications.save(InAppNotification.forStaff(null, "SD-3", "CONFIRMED", "New parcel to assign", "Parcel SD-3 is waiting for a courier."));

        assertThat(unread(userId, "ADMIN")).isEqualTo(adminBefore + 1);
        mockMvc.perform(get("/api/me/notifications").with(user(userId, "ADMIN")))
                .andExpect(jsonPath("$.content[0].title").value("New parcel to assign"));
        assertThat(unread(userId, "CUSTOMER")).isEqualTo(customerBefore);
    }

    @Test
    void openingTheBellMarksNotificationsReadAndOnlyNewOnesCountAgain() throws Exception {
        InAppNotification first = notifications.save(InAppNotification.forUser(userId, null, "SD-4", "PICKED_UP", "Parcel picked up", "…"));
        notifications.save(InAppNotification.forUser(userId, null, "SD-4", "IN_TRANSIT", "Parcel in transit", "…"));
        assertThat(unread(userId, "CUSTOMER")).isEqualTo(2);

        // The screen showed only the older one: the newer one stays unread
        mockMvc.perform(post("/api/me/notifications/seen").with(user(userId, "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"upToId\": " + first.getId() + "}"))
                .andExpect(status().isNoContent());
        assertThat(unread(userId, "CUSTOMER")).isEqualTo(1);
        mockMvc.perform(get("/api/me/notifications").with(user(userId, "CUSTOMER")))
                .andExpect(jsonPath("$.content[0].read").value(false))
                .andExpect(jsonPath("$.content[1].read").value(true));

        // No body = everything read; an older marker never makes messages unread again
        mockMvc.perform(post("/api/me/notifications/seen").with(user(userId, "CUSTOMER"))).andExpect(status().isNoContent());
        assertThat(unread(userId, "CUSTOMER")).isZero();
        mockMvc.perform(post("/api/me/notifications/seen").with(user(userId, "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"upToId\": 1}"))
                .andExpect(status().isNoContent());
        assertThat(unread(userId, "CUSTOMER")).isZero();

        notifications.save(InAppNotification.forUser(userId, null, "SD-4", "DELIVERED", "Parcel delivered", "…"));
        assertThat(unread(userId, "CUSTOMER")).isEqualTo(1);
    }

    @Test
    void eachAdminReadsSharedStaffMessagesOnTheirOwn() throws Exception {
        UUID otherAdmin = UUID.randomUUID();
        notifications.save(InAppNotification.forStaff(null, "SD-5", "ORDER_PLACED", "New order placed", "…"));
        long otherBefore = unread(otherAdmin, "ADMIN");

        mockMvc.perform(post("/api/me/notifications/seen").with(user(userId, "ADMIN"))).andExpect(status().isNoContent());

        assertThat(unread(userId, "ADMIN")).isZero();
        assertThat(unread(otherAdmin, "ADMIN")).isEqualTo(otherBefore);
    }

    private long unread(UUID who, String role) throws Exception {
        String body = mockMvc.perform(get("/api/me/notifications/count").with(user(who, role)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.count")).longValue();
    }

    @Test
    void signInIsRequired() throws Exception {
        mockMvc.perform(get("/api/me/notifications"))
                .andExpect(status().isUnauthorized());
    }
}
