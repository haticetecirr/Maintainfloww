package com.maintainflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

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
 * UC-15 through the real API and database: every change of a work order is in its history with
 * user, time, old and new value and reason (FR-32); the history cannot be changed (FR-33).
 */
class AuditLogIntegrationTest extends IntegrationTest {

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private long version(long id) {
        return workOrderRepository.findById(id).orElseThrow().getVersion();
    }

    private ResultActions act(long id, String action, User user, Map<String, Object> extra) throws Exception {
        Map<String, Object> body = new HashMap<>(extra);
        body.put("version", version(id));
        return mockMvc.perform(post("/api/work-orders/" + id + "/" + action).header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    /** Reports a fault through the API, so the CREATED event is published as in real use. */
    private long report(User operator) throws Exception {
        Equipment e = equipmentRepository.save(new Equipment("AUD-" + System.nanoTime() % 1_000_000_000L,
                "Pres", EquipmentCategory.PRESS, "Pres Holü", Criticality.NORMAL, 45));
        String response = mockMvc.perform(multipart("/api/work-orders/faults")
                        .param("equipmentId", e.getId().toString())
                        .param("title", "Koç inmiyor")
                        .param("description", "Hidrolik basınç düşük")
                        .param("impact", "SLOWED")
                        .param("safetyRisk", "false")
                        .header("Authorization", bearer(operator)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    @Test
    void everyChangeIsRecordedWithUserTimeValuesAndReason() throws Exception {  // TC-FR-32-6
        User operator = createUser(Role.OPERATOR);
        User supervisor = createUser(Role.SUPERVISOR);
        User tech1 = createUser(Role.TECHNICIAN);
        User tech2 = createUser(Role.TECHNICIAN);
        long id = report(operator);

        act(id, "assign", supervisor, Map.of("technicianId", tech1.getId())).andExpect(status().isOk());
        mockMvc.perform(put("/api/work-orders/" + id + "/priority").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("priority", "URGENT", "reason", "Sipariş yetişmeli", "version", version(id)))))
                .andExpect(status().isOk());
        act(id, "assign", supervisor, Map.of("technicianId", tech2.getId(), "reason", "Teknisyen izinli"))
                .andExpect(status().isOk());
        act(id, "start", tech2, Map.of()).andExpect(status().isOk());
        act(id, "hold", tech2, Map.of("reason", "Parça bekleniyor")).andExpect(status().isOk());

        String body = mockMvc.perform(get("/api/work-orders/" + id + "/history")
                        .header("Authorization", bearer(operator)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode history = objectMapper.readTree(body);

        List<String> actions = history.findValuesAsText("action");
        assertThat(actions).containsExactly("CREATED", "ASSIGNED", "PRIORITY_CHANGED", "REASSIGNED",
                "STATUS_CHANGED", "STATUS_CHANGED");

        assertThat(history.get(0).get("userName").asText()).isEqualTo(operator.getFullName());
        assertThat(history.get(0).get("newValue").asText()).isEqualTo("OPEN");
        assertThat(history.get(1).get("newValue").asText()).isEqualTo(tech1.getFullName());
        assertThat(history.get(2).get("oldValue").asText()).isEqualTo("MEDIUM");
        assertThat(history.get(2).get("newValue").asText()).isEqualTo("URGENT");
        assertThat(history.get(2).get("reason").asText()).isEqualTo("Sipariş yetişmeli");
        assertThat(history.get(3).get("oldValue").asText()).isEqualTo(tech1.getFullName());
        assertThat(history.get(3).get("newValue").asText()).isEqualTo(tech2.getFullName());
        assertThat(history.get(3).get("userRole").asText()).isEqualTo("SUPERVISOR");
        assertThat(history.get(5).get("userName").asText()).isEqualTo(tech2.getFullName());
        assertThat(history.get(5).get("oldValue").asText()).isEqualTo("IN_PROGRESS");
        assertThat(history.get(5).get("newValue").asText()).isEqualTo("ON_HOLD");
        assertThat(history.get(5).get("reason").asText()).isEqualTo("Parça bekleniyor");
        assertThat(history.get(5).get("timestamp").asText()).isNotBlank();
    }

    @Test
    void reopenIsRecordedWithReasonAndWho() throws Exception {  // TC-FR-18-4, TC-FR-32-7
        User operator = createUser(Role.OPERATOR);
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        long id = report(operator);
        act(id, "assign", supervisor, Map.of("technicianId", technician.getId())).andExpect(status().isOk());
        act(id, "start", technician, Map.of()).andExpect(status().isOk());
        mockMvc.perform(put("/api/work-orders/" + id + "/work-record").header("Authorization", bearer(technician))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("findings", "a", "actionsTaken", "b", "completionNote", "c",
                        "noPartsUsed", true, "version", version(id))))).andExpect(status().isOk());
        act(id, "complete", technician, Map.of()).andExpect(status().isOk());
        act(id, "close", supervisor, Map.of()).andExpect(status().isOk());
        act(id, "reopen", supervisor, Map.of("reason", "Arıza tekrarladı")).andExpect(status().isOk());

        mockMvc.perform(get("/api/work-orders/" + id + "/history").header("Authorization", bearer(technician)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[-1].action").value("REOPENED"))
                .andExpect(jsonPath("$[-1].oldValue").value("CLOSED"))
                .andExpect(jsonPath("$[-1].newValue").value("ASSIGNED"))
                .andExpect(jsonPath("$[-1].reason").value("Arıza tekrarladı"))
                .andExpect(jsonPath("$[-1].userName").value(supervisor.getFullName()));
    }

    @Test
    void historyCannotBeChangedOrDeleted() throws Exception {  // TC-FR-33-3
        User operator = createUser(Role.OPERATOR);
        User supervisor = createUser(Role.SUPERVISOR);
        long id = report(operator);
        long before = auditLogRepository.countByWorkOrderId(id);
        String url = "/api/work-orders/" + id + "/history";

        mockMvc.perform(delete(url).header("Authorization", bearer(supervisor))).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(put(url).header("Authorization", bearer(supervisor))
                .contentType(MediaType.APPLICATION_JSON).content("[]")).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post(url).header("Authorization", bearer(supervisor))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isMethodNotAllowed());
        assertThat(auditLogRepository.countByWorkOrderId(id)).isEqualTo(before).isEqualTo(1);
    }

    @Test
    void historyOfUnknownWorkOrderAndWithoutToken() throws Exception {  // TC-FR-32-8
        User operator = createUser(Role.OPERATOR);
        mockMvc.perform(get("/api/work-orders/999999999/history").header("Authorization", bearer(operator)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(get("/api/work-orders/1/history")).andExpect(status().isUnauthorized());
    }
}
