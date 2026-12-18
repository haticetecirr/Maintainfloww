package com.maintainflow.workorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.equipment.EquipmentRepository;
import com.maintainflow.equipment.EquipmentStatus;
import com.maintainflow.support.IntegrationTest;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;

/**
 * UC-5 and UC-6 through the real API and database: FR-7 to FR-11, FR-28 (status after a report),
 * NFR-3, NFR-4 and NFR-5.
 */
class FaultReportingIntegrationTest extends IntegrationTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};

    @Autowired
    private EquipmentRepository equipmentRepository;

    private Equipment newEquipment(Criticality criticality) {
        Equipment e = new Equipment("FLT-" + System.nanoTime() % 1_000_000_000L, "Hidrolik Pres",
                EquipmentCategory.PRESS, "Pres Holü", criticality, 45);
        return equipmentRepository.save(e);
    }

    private MockMultipartHttpServletRequestBuilder report(Equipment e, String impact, boolean safetyRisk) {
        MockMultipartHttpServletRequestBuilder request = multipart("/api/work-orders/faults");
        request.param("equipmentId", e.getId().toString())
                .param("title", "Koç inmiyor")
                .param("description", "Hidrolik basınç düşük")
                .param("impact", impact)
                .param("safetyRisk", String.valueOf(safetyRisk));
        return request;
    }

    private long reportAndGetId(User reporter, Equipment e, String impact) throws Exception {
        String body = mockMvc.perform(report(e, impact, false).header("Authorization", bearer(reporter)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    @Test
    void operatorReportsFaultWithPhoto() throws Exception {  // TC-FR-7-3, TC-FR-8-2, TC-FR-11-3, TC-FR-12-7
        User operator = createUser(Role.OPERATOR);
        Equipment e = newEquipment(Criticality.CRITICAL);
        LocalDateTime before = LocalDateTime.now();

        String body = mockMvc.perform(report(e, "SLOWED", false)
                        .file(new MockMultipartFile("photo", "ariza.jpg", "image/jpeg", JPEG))
                        .header("Authorization", bearer(operator)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.type").value("FAULT"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.reporterId").value(operator.getId()))
                .andExpect(jsonPath("$.equipmentCode").value(e.getCode()))
                .andReturn().getResponse().getContentAsString();
        JsonNode created = objectMapper.readTree(body);
        LocalDateTime createdAt = LocalDateTime.parse(created.get("createdAt").asText());
        assertThat(Duration.between(before, createdAt).abs()).isLessThan(Duration.ofMinutes(1));
        assertThat(LocalDateTime.parse(created.get("targetDate").asText())).isEqualTo(createdAt.plusDays(3));

        long id = created.get("id").asLong();
        mockMvc.perform(get("/api/work-orders/" + id).header("Authorization", bearer(operator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPhoto").value(true))
                .andExpect(jsonPath("$.description").value("Hidrolik basınç düşük"))
                .andExpect(jsonPath("$.suggestedPriority").value("HIGH"));
        mockMvc.perform(get("/api/work-orders/" + id + "/photo").header("Authorization", bearer(operator)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(JPEG));
        mockMvc.perform(get("/api/work-orders/" + id + "/photo"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void photoIsOptional() throws Exception {  // TC-FR-8-3
        User operator = createUser(Role.OPERATOR);
        long id = reportAndGetId(operator, newEquipment(Criticality.NORMAL), "NO_IMPACT");
        mockMvc.perform(get("/api/work-orders/" + id).header("Authorization", bearer(operator)))
                .andExpect(jsonPath("$.hasPhoto").value(false))
                .andExpect(jsonPath("$.workOrder.priority").value("LOW"));
        mockMvc.perform(get("/api/work-orders/" + id + "/photo").header("Authorization", bearer(operator)))
                .andExpect(status().isNotFound());
    }

    @Test
    void wrongFileTypeIsRefusedAndNothingIsSaved() throws Exception {  // TC-NFR-5-4
        User operator = createUser(Role.OPERATOR);
        Equipment e = newEquipment(Criticality.NORMAL);

        mockMvc.perform(report(e, "STOPPED", false)
                        .file(new MockMultipartFile("photo", "ariza.jpg", "image/jpeg", "%PDF-1.7".getBytes()))
                        .header("Authorization", bearer(operator)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FILE"));

        mockMvc.perform(get("/api/work-orders").param("equipmentId", e.getId().toString())
                        .header("Authorization", bearer(operator)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void emptyFieldsAreRefusedWithFieldErrors() throws Exception {  // TC-NFR-4-6 empty field
        User operator = createUser(Role.OPERATOR);
        mockMvc.perform(multipart("/api/work-orders/faults")
                        .param("title", " ")
                        .header("Authorization", bearer(operator)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        org.hamcrest.Matchers.hasItems("equipmentId", "title", "description", "impact")));
    }

    @Test
    void inactiveEquipmentCannotBeReported() throws Exception {  // TC-FR-4-6
        User operator = createUser(Role.OPERATOR);
        Equipment e = newEquipment(Criticality.NORMAL);
        e.deactivate();
        equipmentRepository.save(e);

        mockMvc.perform(report(e, "SLOWED", false).header("Authorization", bearer(operator)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].code").value("InactiveEquipment"));
    }

    @Test
    void reportThatStopsProductionMarksEquipmentOutOfOrder() throws Exception {  // TC-FR-28-13 (Observer)
        User operator = createUser(Role.OPERATOR);
        Equipment stopped = newEquipment(Criticality.NORMAL);
        Equipment noImpact = newEquipment(Criticality.NORMAL);

        reportAndGetId(operator, stopped, "STOPPED");
        reportAndGetId(operator, noImpact, "NO_IMPACT");

        assertThat(equipmentRepository.findById(stopped.getId()).orElseThrow().getStatus())
                .isEqualTo(EquipmentStatus.OUT_OF_ORDER);
        assertThat(equipmentRepository.findById(noImpact.getId()).orElseThrow().getStatus())
                .isEqualTo(EquipmentStatus.RUNNING);
    }

    @Test
    void openFaultsOnTheEquipmentAreListedBeforeReporting() throws Exception {  // TC-FR-9-1
        User operator = createUser(Role.OPERATOR);
        User supervisor = createUser(Role.SUPERVISOR);
        Equipment e = newEquipment(Criticality.NORMAL);
        long open = reportAndGetId(operator, e, "SLOWED");
        long rejected = reportAndGetId(operator, e, "SLOWED");
        mockMvc.perform(post("/api/work-orders/" + rejected + "/reject")
                        .header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "Mükerrer", "version", 0))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/work-orders")
                        .param("equipmentId", e.getId().toString())
                        .param("type", "FAULT")
                        .param("active", "true")
                        .header("Authorization", bearer(createUser(Role.OPERATOR))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(open));
    }

    @Test
    void operatorSeesOwnReportsAndAllOpenFaults() throws Exception {  // TC-FR-10-1, TC-FR-10-2
        User me = createUser(Role.OPERATOR);
        User other = createUser(Role.OPERATOR);
        Equipment e = newEquipment(Criticality.NORMAL);
        long mine1 = reportAndGetId(me, e, "NO_IMPACT");
        long mine2 = reportAndGetId(me, e, "STOPPED");
        long theirs = reportAndGetId(other, e, "SLOWED");

        mockMvc.perform(get("/api/work-orders").param("mine", "true").header("Authorization", bearer(me)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder((int) mine1, (int) mine2)))
                .andExpect(jsonPath("$[0].id").value(mine2))  // newest first
                .andExpect(jsonPath("$[0].status").exists())
                .andExpect(jsonPath("$[0].priority").exists())
                .andExpect(jsonPath("$[0].targetDate").exists());

        mockMvc.perform(get("/api/work-orders").param("type", "FAULT").param("active", "true")
                        .header("Authorization", bearer(me)))
                .andExpect(jsonPath("$[*].id", hasItem((int) theirs)));
    }

    @Test
    void commentRulesThroughTheApi() throws Exception {  // TC-FR-10-5, TC-NFR-3-4
        User me = createUser(Role.OPERATOR);
        User other = createUser(Role.OPERATOR);
        User technician = createUser(Role.TECHNICIAN);
        User supervisor = createUser(Role.SUPERVISOR);
        long id = reportAndGetId(me, newEquipment(Criticality.NORMAL), "SLOWED");

        mockMvc.perform(post("/api/work-orders/" + id + "/comments").header("Authorization", bearer(me))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("text", "Hâlâ sızdırıyor"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorName").value(me.getFullName()));
        mockMvc.perform(post("/api/work-orders/" + id + "/comments").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("text", "Bakılacak"))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/work-orders/" + id + "/comments").header("Authorization", bearer(other))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("text", "x"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/work-orders/" + id + "/comments").header("Authorization", bearer(technician))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("text", "x"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(post("/api/work-orders/" + id + "/comments").header("Authorization", bearer(me))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("text", " "))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/work-orders/" + id).header("Authorization", bearer(other)))
                .andExpect(jsonPath("$.comments", hasSize(2)))
                .andExpect(jsonPath("$.comments[0].text").value("Hâlâ sızdırıyor"));
    }

    @Test
    void detailShowsTheOtherRecentWorkOrdersOfTheEquipment() throws Exception {  // TC-FR-19-1 (last 4)
        User operator = createUser(Role.OPERATOR);
        Equipment e = newEquipment(Criticality.NORMAL);
        long first = 0;
        for (int i = 0; i < 6; i++) {
            long id = reportAndGetId(operator, e, "NO_IMPACT");
            if (i == 0) {
                first = id;
            }
        }
        long last = reportAndGetId(operator, e, "NO_IMPACT");
        mockMvc.perform(get("/api/work-orders/" + last).header("Authorization", bearer(operator)))
                .andExpect(jsonPath("$.recentOnEquipment", hasSize(4)))
                .andExpect(jsonPath("$.recentOnEquipment[*].id", not(hasItem((int) last))))
                .andExpect(jsonPath("$.recentOnEquipment[*].id", not(hasItem((int) first))));
    }

    @Test
    void unknownWorkOrderIs404AndNoLoginIs401() throws Exception {
        mockMvc.perform(get("/api/work-orders/999999").header("Authorization", bearer(createUser(Role.OPERATOR))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(get("/api/work-orders")).andExpect(status().isUnauthorized());
    }
}
