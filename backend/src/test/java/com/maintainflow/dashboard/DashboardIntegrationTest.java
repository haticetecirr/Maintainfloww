package com.maintainflow.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.databind.JsonNode;
import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.equipment.EquipmentRepository;
import com.maintainflow.support.IntegrationTest;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.factory.FaultReportCommand;
import com.maintainflow.workorder.factory.WorkOrderFactory;

/**
 * UC-14 through the real API and database: every figure of FR-30. All test classes share one
 * database, so the test compares the figures before and after it adds its own data.
 */
class DashboardIntegrationTest extends IntegrationTest {

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    @Autowired
    private WorkOrderFactory factory;

    private Equipment newEquipment() {
        return equipmentRepository.save(new Equipment("DSH-" + System.nanoTime() % 1_000_000_000L, "Konveyör",
                EquipmentCategory.CONVEYOR, "Montaj Holü", Criticality.NORMAL, 120));
    }

    private JsonNode dashboard(User user) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/dashboard").header("Authorization", bearer(user)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private static List<Long> ids(JsonNode list) {
        List<Long> ids = new ArrayList<>();
        list.forEach(n -> ids.add(n.get("id").asLong()));
        return ids;
    }

    private FaultWorkOrder fault(Equipment e, User reporter) {
        return factory.createFaultWorkOrder(new FaultReportCommand("Bant kayıyor", "Sağa kaçıyor",
                ProductionImpact.NO_IMPACT, false), e, reporter);
    }

    @Test
    void dashboardShowsEveryFigureOfFr30() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        User operator = createUser(Role.OPERATOR);
        User busy = createUser(Role.TECHNICIAN);
        User idle = createUser(Role.TECHNICIAN);
        JsonNode before = dashboard(supervisor);

        // A stopped machine reported through the API: open work order and equipment Out of Order (FR-28).
        Equipment stopped = newEquipment();
        mockMvc.perform(multipart("/api/work-orders/faults").param("equipmentId", stopped.getId().toString())
                .param("title", "Bant koptu").param("description", "Hat durdu").param("impact", "STOPPED")
                .param("safetyRisk", "false").header("Authorization", bearer(operator)))
                .andExpect(status().isCreated());

        // An overdue fault assigned to "busy".
        FaultWorkOrder overdue = fault(newEquipment(), operator);
        overdue.setTargetDate(LocalDateTime.now().minusDays(1));
        overdue.setStatus(WorkOrderStatus.ASSIGNED);
        overdue.setAssignedTechnician(busy);
        workOrderRepository.save(overdue);

        // Reopened and On Hold work orders.
        FaultWorkOrder reopened = fault(newEquipment(), operator);
        reopened.setStatus(WorkOrderStatus.ASSIGNED);
        reopened.incrementReopenCount();
        workOrderRepository.save(reopened);
        FaultWorkOrder onHold = fault(newEquipment(), operator);
        onHold.setStatus(WorkOrderStatus.ON_HOLD);
        workOrderRepository.save(onHold);

        // Planned maintenance due in 3 days, one 2 days late, one done (not counted).
        PlannedWorkOrder dueSoon = workOrderRepository.save(
                factory.createPlannedWorkOrder(newEquipment(), LocalDate.now().plusDays(3)));
        PlannedWorkOrder late = workOrderRepository.save(
                factory.createPlannedWorkOrder(newEquipment(), LocalDate.now().minusDays(2)));
        PlannedWorkOrder done = factory.createPlannedWorkOrder(newEquipment(), LocalDate.now().plusDays(1));
        done.setStatus(WorkOrderStatus.COMPLETED);
        workOrderRepository.save(done);

        JsonNode after = dashboard(supervisor);
        // stopped, overdue, reopened, onHold, dueSoon, late = 6 new open work orders; done is not open.
        assertThat(after.get("openWorkOrders").asLong()).isEqualTo(before.get("openWorkOrders").asLong() + 6);
        // overdue + late
        assertThat(after.get("overdueWorkOrders").asLong()).isEqualTo(before.get("overdueWorkOrders").asLong() + 2);
        assertThat(ids(after.get("outOfOrderEquipment"))).contains(stopped.getId());
        assertThat(ids(after.get("plannedDueNext7Days"))).contains(dueSoon.getId()).doesNotContain(late.getId(), done.getId());
        assertThat(ids(after.get("overduePlanned"))).contains(late.getId()).doesNotContain(dueSoon.getId());
        assertThat(ids(after.get("reopened"))).contains(reopened.getId()).doesNotContain(onHold.getId());
        assertThat(ids(after.get("onHold"))).contains(onHold.getId());
        assertThat(after.get("repeatedFailures").isArray()).isTrue();

        long busyCount = -1;
        long idleCount = -1;
        for (JsonNode row : after.get("technicianWorkload")) {
            if (row.get("technicianId").asLong() == busy.getId()) busyCount = row.get("openWorkOrders").asLong();
            if (row.get("technicianId").asLong() == idle.getId()) idleCount = row.get("openWorkOrders").asLong();
        }
        assertThat(busyCount).isEqualTo(1);
        assertThat(idleCount).as("technicians with no work are listed too").isZero();
    }

    @Test
    void repeatedFailureEquipmentIsOnTheDashboard() throws Exception {
        User operator = createUser(Role.OPERATOR);
        Equipment critical = equipmentRepository.save(new Equipment("DSR-" + System.nanoTime() % 1_000_000_000L,
                "Pres", EquipmentCategory.PRESS, "Pres Holü", Criticality.CRITICAL, 45));
        workOrderRepository.save(fault(critical, operator));
        workOrderRepository.save(fault(critical, operator));

        JsonNode after = dashboard(operator);
        assertThat(ids(after.get("repeatedFailures"))).contains(critical.getId());
    }

    @Test
    void everyRoleSeesTheDashboardButNotAnonymousUsers() throws Exception {
        for (Role role : Role.values()) {
            mockMvc.perform(get("/api/dashboard").header("Authorization", bearer(createUser(role))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.openWorkOrders").isNumber())
                    .andExpect(jsonPath("$.technicianWorkload").isArray());
        }
        mockMvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
    }
}
