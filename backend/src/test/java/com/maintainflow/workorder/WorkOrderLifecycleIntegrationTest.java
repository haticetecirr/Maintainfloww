package com.maintainflow.workorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.equipment.EquipmentRepository;
import com.maintainflow.equipment.EquipmentStatus;
import com.maintainflow.support.IntegrationTest;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.workorder.factory.FaultReportCommand;
import com.maintainflow.workorder.factory.WorkOrderFactory;

/**
 * UC-9 and UC-10 through the real API and database: start, hold, resume, work record, complete,
 * close, send back and reopen (FR-17 to FR-21, FR-28, NFR-3, NFR-12).
 */
class WorkOrderLifecycleIntegrationTest extends IntegrationTest {

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    @Autowired
    private WorkOrderFactory factory;

    private Equipment newEquipment() {
        return equipmentRepository.save(new Equipment("LFC-" + System.nanoTime() % 1_000_000_000L, "Konveyör",
                EquipmentCategory.CONVEYOR, "Montaj Holü", Criticality.NORMAL, 120));
    }

    /** A fault report assigned to the technician through the API. */
    private long assignedFault(User supervisor, User technician, ProductionImpact impact) throws Exception {
        User reporter = createUser(Role.OPERATOR);
        FaultWorkOrder wo = workOrderRepository.save(factory.createFaultWorkOrder(
                new FaultReportCommand("Bant kayıyor", "Bant sağa kaçıyor", impact, false), newEquipment(), reporter));
        Map<String, Object> body = new HashMap<>();
        body.put("technicianId", technician.getId());
        body.put("version", version(wo.getId()));
        post(wo.getId(), "assign", supervisor, body).andExpect(status().isOk());
        return wo.getId();
    }

    private long version(long id) {
        return workOrderRepository.findById(id).orElseThrow().getVersion();
    }

    private WorkOrder load(long id) {
        return workOrderRepository.findById(id).orElseThrow();
    }

    private ResultActions post(long id, String action, User user, Map<String, Object> body) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/work-orders/" + id + "/" + action).header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    /** A lifecycle action with the current version and an optional reason. */
    private ResultActions act(long id, String action, User user, String reason) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("reason", reason);
        body.put("version", version(id));
        return post(id, action, user, body);
    }

    private ResultActions saveRecord(long id, User user, Map<String, Object> record) throws Exception {
        Map<String, Object> body = new HashMap<>(record);
        body.put("version", version(id));
        return mockMvc.perform(put("/api/work-orders/" + id + "/work-record").header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private static Map<String, Object> fullRecord() {
        return Map.of("findings", "Rulman aşınmış", "actionsTaken", "Rulman değiştirildi",
                "completionNote", "Deneme yapıldı, sorun yok", "noPartsUsed", false,
                "parts", List.of(Map.of("name", "Rulman 6204", "code", "RLM-6204", "quantity", 2, "unit", "adet")));
    }

    private EquipmentStatus equipmentStatus(long workOrderId) {
        Long equipmentId = load(workOrderId).getEquipment().getId();
        return equipmentRepository.findById(equipmentId).orElseThrow().getStatus();
    }

    @Test
    void fullLifecycleFromStartToClose() throws Exception {  // TC-FR-17-11, TC-FR-20-7, TC-FR-28-14
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        long id = assignedFault(supervisor, technician, ProductionImpact.SLOWED);
        assertThat(equipmentStatus(id)).isEqualTo(EquipmentStatus.OUT_OF_ORDER);

        act(id, "start", technician, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        saveRecord(id, technician, fullRecord())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workRecord.findings").value("Rulman aşınmış"))
                .andExpect(jsonPath("$.workRecord.parts[0].name").value("Rulman 6204"))
                .andExpect(jsonPath("$.workRecord.parts[0].quantity").value(2))
                .andExpect(jsonPath("$.workOrder.version").value(version(id)));

        act(id, "complete", technician, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        // Still an active fault until the supervisor closes it (FR-28).
        assertThat(equipmentStatus(id)).isEqualTo(EquipmentStatus.OUT_OF_ORDER);

        act(id, "close", supervisor, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
        assertThat(equipmentStatus(id)).isEqualTo(EquipmentStatus.RUNNING);

        mockMvc.perform(get("/api/work-orders/" + id).header("Authorization", bearer(technician)))
                .andExpect(jsonPath("$.workRecord.completionNote").value("Deneme yapıldı, sorun yok"))
                .andExpect(jsonPath("$.workRecord.completedAt").isNotEmpty())
                .andExpect(jsonPath("$.workRecord.closedAt").isNotEmpty());
        // The closed work order is in the equipment history with its findings and parts (FR-5).
        Long equipmentId = load(id).getEquipment().getId();
        mockMvc.perform(get("/api/equipment/" + equipmentId).header("Authorization", bearer(technician)))
                .andExpect(jsonPath("$.history[*].id", hasItem((int) id)));
    }

    @Test
    void technicianSeesOwnWorkOrdersByPriorityAndTargetDate() throws Exception {  // TC-FR-19-2
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        long low = assignedFault(supervisor, technician, ProductionImpact.NO_IMPACT);
        long urgent = assignedFault(supervisor, technician, ProductionImpact.STOPPED);
        assignedFault(supervisor, createUser(Role.TECHNICIAN), ProductionImpact.STOPPED);

        mockMvc.perform(get("/api/work-orders").param("mine", "true")
                        .param("status", "ASSIGNED,IN_PROGRESS,ON_HOLD")
                        .header("Authorization", bearer(technician)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(urgent))
                .andExpect(jsonPath("$[0].equipmentLocation").value("Montaj Holü"))
                .andExpect(jsonPath("$[1].id").value(low));
    }

    @Test
    void holdAndResumeWithReason() throws Exception {  // TC-FR-17-12
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        long id = assignedFault(supervisor, technician, ProductionImpact.NO_IMPACT);
        act(id, "start", technician, null).andExpect(status().isOk());

        act(id, "hold", technician, " ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("reason"));
        act(id, "hold", technician, "Parça bekleniyor")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ON_HOLD"));
        act(id, "resume", technician, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        // A supervisor may also put the work on hold (SRS Section 4).
        act(id, "hold", supervisor, "Hat durduruldu").andExpect(status().isOk());
    }

    @Test
    void completeIsRefusedUntilTheWorkRecordIsComplete() throws Exception {  // TC-FR-21-4
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        long id = assignedFault(supervisor, technician, ProductionImpact.NO_IMPACT);
        act(id, "start", technician, null).andExpect(status().isOk());

        act(id, "complete", technician, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("findings"));

        saveRecord(id, technician, Map.of("findings", "Kayış gevşek", "actionsTaken", "Gerdirildi",
                "completionNote", "Tamam", "noPartsUsed", false)).andExpect(status().isOk());
        act(id, "complete", technician, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].code").value("PartsRequired"));

        saveRecord(id, technician, Map.of("findings", "Kayış gevşek", "actionsTaken", "Gerdirildi",
                "completionNote", "Tamam", "noPartsUsed", true)).andExpect(status().isOk());
        act(id, "complete", technician, null).andExpect(status().isOk());
        assertThat(load(id).getStatus()).isEqualTo(WorkOrderStatus.COMPLETED);
    }

    @Test
    void invalidPartIsRefused() throws Exception {  // TC-NFR-4-7
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        long id = assignedFault(supervisor, technician, ProductionImpact.NO_IMPACT);

        saveRecord(id, technician, Map.of("noPartsUsed", false,
                "parts", List.of(Map.of("name", " ", "quantity", 0, "unit", "adet"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("parts[0].name")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("parts[0].quantity")));
        mockMvc.perform(get("/api/work-orders/" + id).header("Authorization", bearer(technician)))
                .andExpect(jsonPath("$.workRecord.parts.length()").value(0));
    }

    @Test
    void sendBackAndReopenNeedReason() throws Exception {  // TC-FR-17-13, TC-FR-18-3
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        long id = assignedFault(supervisor, technician, ProductionImpact.STOPPED);
        act(id, "start", technician, null).andExpect(status().isOk());
        saveRecord(id, technician, fullRecord()).andExpect(status().isOk());
        act(id, "complete", technician, null).andExpect(status().isOk());

        act(id, "send-back", supervisor, null).andExpect(status().isBadRequest());
        act(id, "send-back", supervisor, "Bant hâlâ kayıyor")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        act(id, "complete", technician, null).andExpect(status().isOk());
        act(id, "close", supervisor, null).andExpect(status().isOk());
        assertThat(equipmentStatus(id)).isEqualTo(EquipmentStatus.RUNNING);

        act(id, "reopen", supervisor, "").andExpect(status().isBadRequest());
        act(id, "reopen", supervisor, "Arıza iki gün sonra tekrarladı")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.technicianId").value(technician.getId()))
                .andExpect(jsonPath("$.reopenCount").value(1))
                .andExpect(jsonPath("$.overdue").value(false));
        // A reopened stopped-production fault makes the machine Out of Order again (FR-28).
        assertThat(equipmentStatus(id)).isEqualTo(EquipmentStatus.OUT_OF_ORDER);
        // The earlier work record is kept for the technician.
        assertThat(load(id).getFindings()).isEqualTo("Rulman aşınmış");
    }

    @Test
    void transitionsOutsideTheTableAreRefused() throws Exception {  // TC-FR-17-14
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        long id = assignedFault(supervisor, technician, ProductionImpact.NO_IMPACT);

        for (String action : List.of("resume", "complete", "close", "send-back", "reopen", "hold")) {
            User actor = List.of("close", "send-back", "reopen").contains(action) ? supervisor : technician;
            act(id, action, actor, "Gerekçe")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        }
        assertThat(load(id).getStatus()).isEqualTo(WorkOrderStatus.ASSIGNED);
    }

    @Test
    void onlyTheRightPeopleChangeTheStatus() throws Exception {  // TC-NFR-3-6
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        User otherTechnician = createUser(Role.TECHNICIAN);
        User operator = createUser(Role.OPERATOR);
        long id = assignedFault(supervisor, technician, ProductionImpact.NO_IMPACT);

        act(id, "start", operator, null).andExpect(status().isForbidden());
        act(id, "start", supervisor, null).andExpect(status().isForbidden());
        act(id, "start", otherTechnician, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        saveRecord(id, otherTechnician, fullRecord()).andExpect(status().isForbidden());
        act(id, "start", technician, null).andExpect(status().isOk());
        saveRecord(id, technician, fullRecord()).andExpect(status().isOk());
        act(id, "complete", technician, null).andExpect(status().isOk());
        act(id, "close", technician, null).andExpect(status().isForbidden());
        act(id, "close", operator, null).andExpect(status().isForbidden());
        assertThat(load(id).getStatus()).isEqualTo(WorkOrderStatus.COMPLETED);
    }

    @Test
    void staleVersionIsRefused() throws Exception {  // TC-NFR-12-4
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        long id = assignedFault(supervisor, technician, ProductionImpact.NO_IMPACT);
        long seen = version(id);
        act(id, "start", technician, null).andExpect(status().isOk());

        post(id, "hold", supervisor, Map.of("reason", "Hat durdu", "version", seen))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));
        assertThat(load(id).getStatus()).isEqualTo(WorkOrderStatus.IN_PROGRESS);
    }
}
