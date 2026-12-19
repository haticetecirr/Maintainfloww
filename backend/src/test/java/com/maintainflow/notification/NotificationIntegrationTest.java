package com.maintainflow.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.fasterxml.jackson.databind.JsonNode;
import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.equipment.EquipmentRepository;
import com.maintainflow.support.IntegrationTest;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.workorder.WorkOrderRepository;

/**
 * UC-13 through the real API and database: notifications are created by the listener when work
 * orders change (FR-29), each user sees and marks only their own, and they cannot be deleted.
 */
class NotificationIntegrationTest extends IntegrationTest {

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    private Equipment newEquipment() {
        return equipmentRepository.save(new Equipment("NTF-" + System.nanoTime() % 1_000_000_000L, "Hidrolik Pres",
                EquipmentCategory.PRESS, "Pres Holü", Criticality.NORMAL, 45));
    }

    /** An operator reports a fault through the API; returns the new work order id. */
    private long report(User operator, String impact) throws Exception {
        String body = mockMvc.perform(multipart("/api/work-orders/faults")
                        .param("equipmentId", newEquipment().getId().toString())
                        .param("title", "Koç inmiyor").param("description", "Hidrolik basınç düşük")
                        .param("impact", impact).param("safetyRisk", "false")
                        .header("Authorization", bearer(operator)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private long version(long id) {
        return workOrderRepository.findById(id).orElseThrow().getVersion();
    }

    private ResultActions post(String url, User user, Object body) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post(url).header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private JsonNode list(User user) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/notifications").header("Authorization", bearer(user)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode find(User user, long workOrderId, String type) throws Exception {
        for (JsonNode n : list(user)) {
            if (n.get("workOrderId").asLong() == workOrderId && n.get("type").asText().equals(type)) {
                return n;
            }
        }
        return null;
    }

    private long unread(User user) throws Exception {
        String body = mockMvc.perform(get("/api/notifications/unread-count").header("Authorization", bearer(user)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("count").asLong();
    }

    @Test
    void newUrgentFaultNotifiesSupervisorsHighlighted() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        User operator = createUser(Role.OPERATOR);
        long id = report(operator, "STOPPED");

        JsonNode n = find(supervisor, id, "NEW_FAULT");
        assertThat(n).isNotNull();
        assertThat(n.get("urgent").asBoolean()).isTrue();
        assertThat(n.get("read").asBoolean()).isFalse();
        assertThat(n.get("title").asText()).isEqualTo("Koç inmiyor");
        assertThat(n.get("priority").asText()).isEqualTo("URGENT");
        assertThat(n.get("equipmentCode").asText()).startsWith("NTF-");
        // The reporter is not notified about their own report.
        assertThat(list(operator)).isEmpty();
    }

    @Test
    void technicianIsNotifiedOnlyAboutOwnWorkOrders() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        User tech1 = createUser(Role.TECHNICIAN);
        User tech2 = createUser(Role.TECHNICIAN);
        long id = report(createUser(Role.OPERATOR), "SLOWED");

        post("/api/work-orders/" + id + "/assign", supervisor, Map.of("technicianId", tech1.getId(), "version", version(id)))
                .andExpect(status().isOk());
        assertThat(find(tech1, id, "ASSIGNED")).isNotNull();
        assertThat(list(tech2)).isEmpty();

        post("/api/work-orders/" + id + "/assign", supervisor, Map.of("technicianId", tech2.getId(),
                "reason", "Uzmanlık gerekiyor", "version", version(id))).andExpect(status().isOk());
        assertThat(find(tech1, id, "UNASSIGNED")).isNotNull();
        assertThat(find(tech2, id, "ASSIGNED")).isNotNull();
    }

    @Test
    void rejectedReportNotifiesTheOperator() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        User operator = createUser(Role.OPERATOR);
        long id = report(operator, "NO_IMPACT");
        post("/api/work-orders/" + id + "/reject", supervisor, Map.of("reason", "Mükerrer kayıt", "version", version(id)))
                .andExpect(status().isOk());
        assertThat(find(operator, id, "REJECTED")).isNotNull();
    }

    @Test
    void userMarksOwnNotificationsAsRead() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        User other = createUser(Role.SUPERVISOR);
        report(createUser(Role.OPERATOR), "SLOWED");
        report(createUser(Role.OPERATOR), "SLOWED");

        long before = unread(supervisor);
        assertThat(before).isGreaterThanOrEqualTo(2);
        long nid = list(supervisor).get(0).get("id").asLong();

        // Someone else's notification: 404, and it stays unread.
        mockMvc.perform(MockMvcRequestBuilders.post("/api/notifications/" + nid + "/read")
                .header("Authorization", bearer(other))).andExpect(status().isNotFound());
        assertThat(unread(supervisor)).isEqualTo(before);

        mockMvc.perform(MockMvcRequestBuilders.post("/api/notifications/" + nid + "/read")
                        .header("Authorization", bearer(supervisor)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.read").value(true));
        assertThat(unread(supervisor)).isEqualTo(before - 1);

        mockMvc.perform(MockMvcRequestBuilders.post("/api/notifications/read-all").header("Authorization", bearer(supervisor)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.updated").value(before - 1));
        assertThat(unread(supervisor)).isZero();
        list(supervisor).forEach(n -> assertThat(n.get("read").asBoolean()).isTrue());
        assertThat(unread(other)).isGreaterThanOrEqualTo(2);
    }

    @Test
    void notificationsCannotBeDeletedAndNeedLogin() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        report(createUser(Role.OPERATOR), "SLOWED");
        long nid = list(supervisor).get(0).get("id").asLong();
        mockMvc.perform(delete("/api/notifications").header("Authorization", bearer(supervisor)))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(delete("/api/notifications/" + nid + "/read").header("Authorization", bearer(supervisor)))
                .andExpect(status().isMethodNotAllowed());
        assertThat(list(supervisor)).isNotEmpty();
        mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/notifications/unread-count")).andExpect(status().isUnauthorized());
    }
}
