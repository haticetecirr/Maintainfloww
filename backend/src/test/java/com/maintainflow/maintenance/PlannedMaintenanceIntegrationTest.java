package com.maintainflow.maintenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
import com.maintainflow.equipment.EquipmentStatus;
import com.maintainflow.support.IntegrationTest;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.factory.FaultReportCommand;
import com.maintainflow.workorder.factory.WorkOrderFactory;

/**
 * UC-11 and UC-12 through the real service, API and database: the daily job (FR-23), overdue
 * notifications (FR-24), maintenance dates after completion (FR-25), the postponed maintenance
 * list and the new planned date (FR-26, FR-27).
 * <p>
 * The daily job is called with a "today" in the past (1999/2000), so it only sees the equipment
 * that the test itself creates, even though all test classes share one database.
 */
class PlannedMaintenanceIntegrationTest extends IntegrationTest {

    @Autowired
    private PlannedMaintenanceService maintenanceService;

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    @Autowired
    private WorkOrderFactory factory;

    private Equipment equipment(LocalDate nextMaintenance) {
        Equipment e = new Equipment("PM-" + System.nanoTime() % 1_000_000_000L, "Vidalı Kompresör",
                EquipmentCategory.COMPRESSOR, "Kompresör Odası", Criticality.NORMAL, 90);
        e.setNextMaintenanceDate(nextMaintenance);
        return equipmentRepository.save(e);
    }

    /** The planned work orders of the equipment, through the API. */
    private JsonNode plannedOf(Equipment e, User user) throws Exception {
        String body = mockMvc.perform(get("/api/work-orders").param("equipmentId", e.getId().toString())
                        .param("type", "PLANNED").header("Authorization", bearer(user)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    /** Runs the daily job on the given day and returns the id of the equipment's planned work order. */
    private long createPlanned(Equipment e, LocalDate today, User supervisor) throws Exception {
        maintenanceService.createDuePlannedWorkOrders(today);
        JsonNode list = plannedOf(e, supervisor);
        assertThat(list).hasSize(1);
        return list.get(0).get("id").asLong();
    }

    private long version(long id) {
        return workOrderRepository.findById(id).orElseThrow().getVersion();
    }

    private ResultActions post(long id, String action, User user, Map<String, Object> body) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/work-orders/" + id + "/" + action)
                .header("Authorization", bearer(user)).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions act(long id, String action, User user, String reason) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("reason", reason);
        body.put("version", version(id));
        return post(id, action, user, body);
    }

    private void assign(long id, User supervisor, User technician) throws Exception {
        post(id, "assign", supervisor, Map.of("technicianId", technician.getId(), "version", version(id)))
                .andExpect(status().isOk());
    }

    private ResultActions changeDate(long id, User user, LocalDate date, String reason, long version) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("plannedDate", date == null ? null : date.toString());
        body.put("reason", reason);
        body.put("version", version);
        return mockMvc.perform(put("/api/work-orders/" + id + "/planned-date").header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private JsonNode getJson(String url, User user) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get(url).header("Authorization", bearer(user)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private List<String> notificationTypes(User user, long workOrderId) throws Exception {
        List<String> types = new ArrayList<>();
        for (JsonNode n : getJson("/api/notifications", user)) {
            if (n.get("workOrderId").asLong() == workOrderId) {
                types.add(n.get("type").asText());
            }
        }
        return types;
    }

    private JsonNode postponedItem(long id, User user) throws Exception {
        for (JsonNode item : getJson("/api/work-orders/postponed", user)) {
            if (item.get("workOrder").get("id").asLong() == id) {
                return item;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- FR-23

    @Test
    void dailyJobCreatesPlannedWorkOrderSevenDaysBeforeTheDateOnlyOnce() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        LocalDate today = LocalDate.of(2000, 1, 1);
        Equipment due = equipment(today.plusDays(7));
        Equipment later = equipment(today.plusDays(8));

        maintenanceService.createDuePlannedWorkOrders(today);
        maintenanceService.createDuePlannedWorkOrders(today);   // a second run creates nothing new

        JsonNode list = plannedOf(due, supervisor);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).get("status").asText()).isEqualTo("OPEN");
        assertThat(list.get(0).get("priority").asText()).isEqualTo("MEDIUM");
        assertThat(list.get(0).get("plannedDate").asText()).isEqualTo("2000-01-08");
        assertThat(plannedOf(later, supervisor)).isEmpty();

        long id = list.get(0).get("id").asLong();
        // Reminder for the supervisors; the creation is audited as a system change.
        assertThat(notificationTypes(supervisor, id)).containsExactly("PM_CREATED");
        JsonNode history = getJson("/api/work-orders/" + id + "/history", supervisor);
        assertThat(history.get(0).get("action").asText()).isEqualTo("CREATED");
        assertThat(history.get(0).get("userName").isNull()).isTrue();
    }

    @Test
    void inactiveEquipmentGetsNoPlannedWorkOrder() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        Equipment e = equipment(LocalDate.of(2000, 1, 3));
        e.deactivate();
        equipmentRepository.save(e);
        maintenanceService.createDuePlannedWorkOrders(LocalDate.of(2000, 1, 1));
        assertThat(plannedOf(e, supervisor)).isEmpty();
    }

    // ---------------------------------------------------------------- FR-25, FR-28

    @Test
    void completingPlannedWorkOrderUpdatesMaintenanceDates() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        Equipment e = equipment(LocalDate.of(2000, 1, 3));
        long id = createPlanned(e, LocalDate.of(2000, 1, 1), supervisor);

        assign(id, supervisor, technician);
        act(id, "start", technician, null).andExpect(status().isOk());
        assertThat(equipmentRepository.findById(e.getId()).orElseThrow().getStatus())
                .isEqualTo(EquipmentStatus.UNDER_MAINTENANCE);

        Map<String, Object> record = new HashMap<>();
        record.put("findings", "Yağ seviyesi düşük");
        record.put("actionsTaken", "Yağ ve filtre değiştirildi");
        record.put("completionNote", "Periyodik bakım tamam");
        record.put("noPartsUsed", true);
        record.put("version", version(id));
        mockMvc.perform(put("/api/work-orders/" + id + "/work-record").header("Authorization", bearer(technician))
                .contentType(MediaType.APPLICATION_JSON).content(json(record))).andExpect(status().isOk());
        act(id, "complete", technician, null).andExpect(status().isOk());

        Equipment updated = equipmentRepository.findById(e.getId()).orElseThrow();
        LocalDate today = LocalDate.now();
        assertThat(updated.getLastMaintenanceDate()).isEqualTo(today);
        assertThat(updated.getNextMaintenanceDate()).isEqualTo(today.plusDays(90));
        assertThat(updated.getStatus()).isEqualTo(EquipmentStatus.RUNNING);
        // Completed work is no longer postponed, even though its date has passed.
        assertThat(postponedItem(id, supervisor)).isNull();
        assertThat(notificationTypes(supervisor, id)).contains("COMPLETED");
    }

    // ---------------------------------------------------------------- FR-24

    @Test
    void overdueWorkOrderIsNotifiedOnlyOnce() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        Equipment e = equipment(LocalDate.of(1999, 12, 3));
        long id = createPlanned(e, LocalDate.of(1999, 12, 1), supervisor);
        assign(id, supervisor, technician);

        LocalDateTime now = LocalDateTime.of(1999, 12, 5, 6, 0);
        assertThat(maintenanceService.notifyOverdue(now)).isGreaterThanOrEqualTo(1);
        maintenanceService.notifyOverdue(now);

        assertThat(notificationTypes(technician, id)).containsExactly("TARGET_DATE_PASSED", "ASSIGNED");
        assertThat(notificationTypes(supervisor, id)).containsExactly("TARGET_DATE_PASSED", "PM_CREATED");
        assertThat(workOrderRepository.findById(id).orElseThrow().isOverdueNotified()).isTrue();
        // Shown in red in the lists (FR-24) but not written to the audit log (it is not a change).
        assertThat(plannedOf(e, supervisor).get(0).get("overdue").asBoolean()).isTrue();
        JsonNode history = getJson("/api/work-orders/" + id + "/history", supervisor);
        history.forEach(h -> assertThat(h.get("action").asText()).isNotEqualTo("TARGET_DATE_PASSED"));
    }

    // ---------------------------------------------------------------- FR-26, FR-27

    @Test
    void postponedListShowsPausedAndLateMaintenanceAndSupervisorSetsNewDate() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        User operator = createUser(Role.OPERATOR);
        long id = createPlanned(equipment(LocalDate.of(2000, 1, 3)), LocalDate.of(2000, 1, 1), supervisor);
        assign(id, supervisor, technician);

        // Past its planned date: postponed, visible to every role.
        JsonNode item = postponedItem(id, operator);
        assertThat(item).isNotNull();
        assertThat(item.get("originalPlannedDate").asText()).isEqualTo("2000-01-03");
        assertThat(item.get("daysLate").asLong()).isPositive();
        assertThat(item.get("workOrder").get("overdue").asBoolean()).isTrue();

        LocalDate newDate = LocalDate.now().plusDays(5);
        changeDate(id, technician, newDate, null, version(id)).andExpect(status().isForbidden());
        changeDate(id, supervisor, LocalDate.now().minusDays(1), null, version(id))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("plannedDate"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("PastDate"));
        changeDate(id, supervisor, null, null, version(id)).andExpect(status().isBadRequest());
        changeDate(id, supervisor, newDate, null, version(id) - 1)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));

        changeDate(id, supervisor, newDate, "Yedek parça gecikti", version(id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plannedDate").value(newDate.toString()))
                .andExpect(jsonPath("$.overdue").value(false));

        // No longer late and not On Hold: it leaves the list; the original date stays in the record.
        assertThat(postponedItem(id, supervisor)).isNull();
        JsonNode history = getJson("/api/work-orders/" + id + "/history", supervisor);
        JsonNode last = history.get(history.size() - 1);
        assertThat(last.get("action").asText()).isEqualTo("PLANNED_DATE_CHANGED");
        assertThat(last.get("oldValue").asText()).isEqualTo("2000-01-03");
        assertThat(last.get("newValue").asText()).isEqualTo(newDate.toString());
        assertThat(last.get("reason").asText()).isEqualTo("Yedek parça gecikti");
    }

    @Test
    void maintenanceInterruptedByUrgentFaultIsPostponedWithItsLink() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        LocalDate future = LocalDate.now().plusDays(3);
        Equipment e = equipment(future);
        long pmId = createPlanned(e, LocalDate.now(), supervisor);
        assign(pmId, supervisor, technician);
        act(pmId, "start", technician, null).andExpect(status().isOk());
        // In progress and not late yet: not postponed.
        assertThat(postponedItem(pmId, supervisor)).isNull();

        FaultWorkOrder urgent = workOrderRepository.save(factory.createFaultWorkOrder(
                new FaultReportCommand("Hortum patladı", "Yağ boşaldı", ProductionImpact.STOPPED, true),
                equipment(null), createUser(Role.OPERATOR)));
        Map<String, Object> body = new HashMap<>();
        body.put("technicianId", technician.getId());
        body.put("version", version(urgent.getId()));
        body.put("confirmPausePm", true);
        post(urgent.getId(), "assign", supervisor, body).andExpect(status().isOk());

        JsonNode item = postponedItem(pmId, supervisor);
        assertThat(item).isNotNull();
        assertThat(item.get("workOrder").get("status").asText()).isEqualTo("ON_HOLD");
        assertThat(item.get("interruptedById").asLong()).isEqualTo(urgent.getId());
        assertThat(item.get("interruptedByTitle").asText()).isEqualTo("Hortum patladı");
        assertThat(item.get("daysLate").asLong()).isZero();
    }

    @Test
    void faultWorkOrderHasNoPlannedDate() throws Exception {
        User supervisor = createUser(Role.SUPERVISOR);
        FaultWorkOrder fault = workOrderRepository.save(factory.createFaultWorkOrder(
                new FaultReportCommand("Bant kayıyor", "Sağa kaçıyor", ProductionImpact.SLOWED, false),
                equipment(null), createUser(Role.OPERATOR)));
        changeDate(fault.getId(), supervisor, LocalDate.now().plusDays(2), null, version(fault.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].code").value("NotPlanned"));
    }

    @Test
    void postponedListNeedsLogin() throws Exception {
        mockMvc.perform(get("/api/work-orders/postponed")).andExpect(status().isUnauthorized());
    }
}
