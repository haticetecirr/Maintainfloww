package com.maintainflow.workorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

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
 * UC-7 and UC-8 through the real API and database: review queue, priority, assignment,
 * reassignment and rejection (FR-11 to FR-17, FR-26, NFR-3, NFR-11, NFR-12).
 */
class ReviewAssignmentIntegrationTest extends IntegrationTest {

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    @Autowired
    private WorkOrderFactory factory;

    private Equipment newEquipment() {
        return equipmentRepository.save(new Equipment("RVW-" + System.nanoTime() % 1_000_000_000L, "Konveyör",
                EquipmentCategory.CONVEYOR, "Montaj Holü", Criticality.NORMAL, 120));
    }

    private FaultWorkOrder newFault(ProductionImpact impact) {
        User reporter = createUser(Role.OPERATOR);
        return workOrderRepository.save(factory.createFaultWorkOrder(
                new FaultReportCommand("Bant kayıyor", "Bant sağa kaçıyor", impact, false), newEquipment(), reporter));
    }

    private long version(long id) {
        return workOrderRepository.findById(id).orElseThrow().getVersion();
    }

    private ResultActions postJson(String url, User user, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions assign(long id, User supervisor, User technician, String reason, boolean confirm)
            throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("technicianId", technician.getId());
        body.put("reason", reason);
        body.put("version", version(id));
        body.put("confirmPausePm", confirm);
        return postJson("/api/work-orders/" + id + "/assign", supervisor, body);
    }

    @Test
    void newReportsAppearInTheReviewQueue() throws Exception {  // TC-FR-11-4
        User supervisor = createUser(Role.SUPERVISOR);
        FaultWorkOrder wo = newFault(ProductionImpact.SLOWED);

        mockMvc.perform(get("/api/work-orders").param("status", "OPEN").param("type", "FAULT")
                        .header("Authorization", bearer(supervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(wo.getId().intValue())));
    }

    @Test
    void supervisorAssignsAndTechnicianWorkloadGrows() throws Exception {  // TC-FR-14-6
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        FaultWorkOrder wo = newFault(ProductionImpact.SLOWED);

        assign(wo.getId(), supervisor, technician, null, false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.technicianId").value(technician.getId()))
                .andExpect(jsonPath("$.technicianName").value(technician.getFullName()));

        mockMvc.perform(get("/api/users/technicians").header("Authorization", bearer(supervisor)))
                .andExpect(jsonPath("$[?(@.id == " + technician.getId() + ")].openWorkOrderCount").value(hasItem(1)));
        mockMvc.perform(get("/api/work-orders").param("mine", "true").header("Authorization", bearer(technician)))
                .andExpect(jsonPath("$[*].id", hasItem(wo.getId().intValue())));
    }

    @Test
    void reassignNeedsReason() throws Exception {  // TC-FR-15-5
        User supervisor = createUser(Role.SUPERVISOR);
        User tech1 = createUser(Role.TECHNICIAN);
        User tech2 = createUser(Role.TECHNICIAN);
        FaultWorkOrder wo = newFault(ProductionImpact.SLOWED);
        assign(wo.getId(), supervisor, tech1, null, false).andExpect(status().isOk());

        assign(wo.getId(), supervisor, tech2, "", false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("reason"));
        assign(wo.getId(), supervisor, tech2, "Mekanik değil elektrik arızası", false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.technicianId").value(tech2.getId()));
    }

    @Test
    void onlySupervisorsReviewAndAssign() throws Exception {  // TC-NFR-3-5 unauthorized user
        User operator = createUser(Role.OPERATOR);
        User technician = createUser(Role.TECHNICIAN);
        FaultWorkOrder wo = newFault(ProductionImpact.SLOWED);

        assign(wo.getId(), operator, technician, null, false)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        assign(wo.getId(), technician, technician, null, false).andExpect(status().isForbidden());
        postJson("/api/work-orders/" + wo.getId() + "/reject", operator, Map.of("reason", "x", "version", 0))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/work-orders/" + wo.getId() + "/priority").header("Authorization", bearer(technician))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("priority", "URGENT", "reason", "x", "version", 0))))
                .andExpect(status().isForbidden());

        assertThat(workOrderRepository.findById(wo.getId()).orElseThrow().getStatus()).isEqualTo(WorkOrderStatus.OPEN);
    }

    @Test
    void supervisorChangesPriorityAndTargetDateFollows() throws Exception {  // TC-FR-12-8, TC-FR-13-3
        User supervisor = createUser(Role.SUPERVISOR);
        FaultWorkOrder wo = newFault(ProductionImpact.NO_IMPACT);  // suggested LOW

        mockMvc.perform(put("/api/work-orders/" + wo.getId() + "/priority").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("priority", "URGENT", "version", version(wo.getId())))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("URGENT"));

        WorkOrder saved = workOrderRepository.findById(wo.getId()).orElseThrow();
        assertThat(saved.getTargetDate()).isEqualTo(saved.getCreatedAt().plusDays(1));
    }

    @Test
    void rejectNeedsReasonAndKeepsTheRecord() throws Exception {  // TC-FR-16-5, TC-NFR-11-6
        User supervisor = createUser(Role.SUPERVISOR);
        FaultWorkOrder wo = newFault(ProductionImpact.STOPPED);
        Long equipmentId = wo.getEquipment().getId();
        assertThat(equipmentRepository.findById(equipmentId).orElseThrow().getStatus())
                .isEqualTo(EquipmentStatus.RUNNING);  // saved without event in this test

        postJson("/api/work-orders/" + wo.getId() + "/reject", supervisor, Map.of("reason", " ", "version", 0))
                .andExpect(status().isBadRequest());
        postJson("/api/work-orders/" + wo.getId() + "/reject", supervisor,
                Map.of("reason", "Yanlış makine seçilmiş", "version", version(wo.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        assertThat(workOrderRepository.findById(wo.getId())).isPresent();
        mockMvc.perform(delete("/api/work-orders/" + wo.getId()).header("Authorization", bearer(supervisor)))
                .andExpect(status().is4xxClientError());
        assertThat(workOrderRepository.findById(wo.getId())).isPresent();
    }

    @Test
    void invalidTransitionsAre409AndChangeNothing() throws Exception {  // TC-FR-17-2
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        FaultWorkOrder wo = newFault(ProductionImpact.SLOWED);
        assign(wo.getId(), supervisor, technician, null, false).andExpect(status().isOk());

        postJson("/api/work-orders/" + wo.getId() + "/reject", supervisor,
                Map.of("reason", "Geç kaldı", "version", version(wo.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));

        WorkOrder rejected = newFault(ProductionImpact.SLOWED);
        rejected.setStatus(WorkOrderStatus.REJECTED);
        workOrderRepository.save(rejected);
        assign(rejected.getId(), supervisor, technician, "x", false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        assertThat(workOrderRepository.findById(wo.getId()).orElseThrow().getStatus())
                .isEqualTo(WorkOrderStatus.ASSIGNED);
    }

    @Test
    void secondChangeWithOldVersionIsRefused() throws Exception {  // TC-NFR-12-2
        User supervisor1 = createUser(Role.SUPERVISOR);
        User supervisor2 = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        FaultWorkOrder wo = newFault(ProductionImpact.SLOWED);
        long seenByBoth = version(wo.getId());

        postJson("/api/work-orders/" + wo.getId() + "/assign", supervisor1,
                Map.of("technicianId", technician.getId(), "version", seenByBoth))
                .andExpect(status().isOk());
        postJson("/api/work-orders/" + wo.getId() + "/reject", supervisor2,
                Map.of("reason", "Mükerrer", "version", seenByBoth))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));
    }

    @Test
    void urgentFaultDuringPlannedMaintenanceNeedsConfirmation() throws Exception {  // TC-FR-26-4
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        Equipment pmEquipment = newEquipment();
        PlannedWorkOrder pm = factory.createPlannedWorkOrder(pmEquipment, LocalDate.now());
        pm.setAssignedTechnician(technician);
        pm.setStatus(WorkOrderStatus.IN_PROGRESS);
        pm = workOrderRepository.save(pm);
        FaultWorkOrder urgent = newFault(ProductionImpact.STOPPED);

        assign(urgent.getId(), supervisor, technician, null, false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PM_CONFLICT"))
                .andExpect(jsonPath("$.details.workOrderId").value(pm.getId()))
                .andExpect(jsonPath("$.details.equipmentCode").value(pmEquipment.getCode()));
        assertThat(workOrderRepository.findById(urgent.getId()).orElseThrow().getStatus())
                .isEqualTo(WorkOrderStatus.OPEN);

        assign(urgent.getId(), supervisor, technician, null, true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"));

        PlannedWorkOrder paused = (PlannedWorkOrder) workOrderRepository.findById(pm.getId()).orElseThrow();
        assertThat(paused.getStatus()).isEqualTo(WorkOrderStatus.ON_HOLD);
        assertThat(paused.getInterruptedBy().getId()).isEqualTo(urgent.getId());
        // FR-28: an opened machine on hold still shows "under maintenance"
        assertThat(equipmentRepository.findById(pmEquipment.getId()).orElseThrow().getStatus())
                .isEqualTo(EquipmentStatus.UNDER_MAINTENANCE);
    }

    @Test
    void closedAndRejectedReportsAreNotInTheActiveList() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        FaultWorkOrder wo = newFault(ProductionImpact.SLOWED);
        postJson("/api/work-orders/" + wo.getId() + "/reject", supervisor,
                Map.of("reason", "Mükerrer", "version", version(wo.getId()))).andExpect(status().isOk());

        mockMvc.perform(get("/api/work-orders").param("active", "true").header("Authorization", bearer(supervisor)))
                .andExpect(jsonPath("$[*].id", not(hasItem(wo.getId().intValue()))));
        mockMvc.perform(get("/api/work-orders").param("status", "OPEN,REJECTED")
                        .header("Authorization", bearer(supervisor)))
                .andExpect(jsonPath("$[*].id", hasItem(wo.getId().intValue())));
    }
}
