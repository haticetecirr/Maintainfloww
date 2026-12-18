package com.maintainflow.equipment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;

import com.maintainflow.support.IntegrationTest;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PartUsage;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.WorkOrderStatus;

/**
 * FR-3 to FR-6, FR-31, NFR-3, NFR-4, NFR-11: the equipment register through the real API and database.
 */
class EquipmentIntegrationTest extends IntegrationTest {

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    private static int counter;

    /** A unique equipment code, because all tests share one database. */
    private static String uniqueCode(String prefix) {
        counter++;
        return prefix + "-" + (System.nanoTime() % 1_000_000_000L) + counter;
    }

    private Equipment saveEquipment(String code, String name, EquipmentCategory category, Criticality criticality) {
        Equipment e = new Equipment(code, name, category, "Hol A", criticality, 30);
        e.setNextMaintenanceDate(LocalDate.now().plusDays(30));
        return equipmentRepository.save(e);
    }

    private Map<String, Object> body(String code) {
        Map<String, Object> body = new HashMap<>();
        body.put("code", code);
        body.put("name", "CNC Torna");
        body.put("category", "CNC");
        body.put("location", "Talaşlı İmalat Holü");
        body.put("brand", "Mazak");
        body.put("model", "QTN-200");
        body.put("serialNumber", "SN-1");
        body.put("criticality", "CRITICAL");
        body.put("maintenanceIntervalDays", 60);
        body.put("lastMaintenanceDate", LocalDate.now().minusDays(10).toString());
        return body;
    }

    private FaultWorkOrder fault(Equipment e, User reporter, WorkOrderStatus status, LocalDateTime createdAt) {
        FaultWorkOrder wo = new FaultWorkOrder(e, reporter, "Yağ kaçağı", "Açıklama", ProductionImpact.SLOWED, false);
        wo.setStatus(status);
        wo.setPriority(Priority.MEDIUM);
        if (createdAt != null) {
            ReflectionTestUtils.setField(wo, "createdAt", createdAt);
        }
        return workOrderRepository.save(wo);
    }

    @Test
    void supervisorCreatesEquipment() throws Exception {  // TC-FR-3-8, TC-FR-22-3
        User supervisor = createUser(Role.SUPERVISOR);
        String code = uniqueCode("cnc");

        mockMvc.perform(post("/api/equipment").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body(code))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.code").value(code.toUpperCase()))
                .andExpect(jsonPath("$.criticality").value("CRITICAL"))
                .andExpect(jsonPath("$.status").value("RUNNING"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.nextMaintenanceDate").value(LocalDate.now().plusDays(50).toString()));

        assertThat(equipmentRepository.findByCode(code.toUpperCase())).isPresent();
    }

    @Test
    void duplicateCodeReturns400OnCodeField() throws Exception {  // TC-FR-3-9
        User supervisor = createUser(Role.SUPERVISOR);
        Equipment existing = saveEquipment(uniqueCode("PRS"), "Pres", EquipmentCategory.PRESS, Criticality.NORMAL);

        mockMvc.perform(post("/api/equipment").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body(existing.getCode().toLowerCase()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("code"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("Duplicate"));
    }

    @Test
    void invalidFieldsReturn400WithFieldErrors() throws Exception {  // TC-NFR-4-5
        User supervisor = createUser(Role.SUPERVISOR);
        Map<String, Object> body = body("bad code!");
        body.put("name", "");
        body.put("category", null);
        body.put("maintenanceIntervalDays", 0);

        mockMvc.perform(post("/api/equipment").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("code")))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("name")))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("category")))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("maintenanceIntervalDays")));
    }

    @Test
    void operatorAndTechnicianCannotChangeEquipment() throws Exception {  // TC-NFR-3-2
        User operator = createUser(Role.OPERATOR);
        User technician = createUser(Role.TECHNICIAN);
        Equipment e = saveEquipment(uniqueCode("KMP"), "Kompresör", EquipmentCategory.COMPRESSOR, Criticality.NORMAL);

        mockMvc.perform(post("/api/equipment").header("Authorization", bearer(operator))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body(uniqueCode("X")))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(put("/api/equipment/" + e.getId()).header("Authorization", bearer(technician))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body(e.getCode()))))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/equipment/" + e.getId() + "/deactivate").header("Authorization", bearer(operator)))
                .andExpect(status().isForbidden());
    }

    @Test
    void everyRoleCanViewListAndDetail() throws Exception {  // TC-FR-5-2, TC-NFR-3-3
        Equipment e = saveEquipment(uniqueCode("KNV"), "Konveyör", EquipmentCategory.CONVEYOR, Criticality.NORMAL);
        for (Role role : Role.values()) {
            User user = createUser(role);
            mockMvc.perform(get("/api/equipment").header("Authorization", bearer(user)))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/equipment/" + e.getId()).header("Authorization", bearer(user)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.equipment.code").value(e.getCode()));
        }
        mockMvc.perform(get("/api/equipment")).andExpect(status().isUnauthorized());
    }

    @Test
    void supervisorEditsEquipmentButCannotSetStatus() throws Exception {  // TC-FR-3-10, TC-FR-28-10
        User supervisor = createUser(Role.SUPERVISOR);
        Equipment e = saveEquipment(uniqueCode("KRB"), "Robot", EquipmentCategory.WELDING_ROBOT, Criticality.NORMAL);
        Map<String, Object> body = body(e.getCode());
        body.put("name", "Kaynak Robotu 9");
        body.put("status", "OUT_OF_ORDER");

        mockMvc.perform(put("/api/equipment/" + e.getId()).header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Kaynak Robotu 9"))
                .andExpect(jsonPath("$.status").value("RUNNING"));
    }

    @Test
    void editUnknownEquipmentReturns404() throws Exception {  // TC-FR-3-11
        User supervisor = createUser(Role.SUPERVISOR);
        mockMvc.perform(put("/api/equipment/999999").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body(uniqueCode("X")))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void deactivatedEquipmentStaysInDatabaseAndIsHiddenFromActiveList() throws Exception {  // TC-FR-4-3, TC-NFR-11-4
        User supervisor = createUser(Role.SUPERVISOR);
        Equipment e = saveEquipment(uniqueCode("YRD"), "Yardımcı", EquipmentCategory.AUXILIARY, Criticality.NORMAL);

        mockMvc.perform(patch("/api/equipment/" + e.getId() + "/deactivate").header("Authorization", bearer(supervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        assertThat(equipmentRepository.findById(e.getId())).get().extracting(Equipment::isActive).isEqualTo(false);
        mockMvc.perform(get("/api/equipment").param("active", "true").header("Authorization", bearer(supervisor)))
                .andExpect(jsonPath("$[*].code").value(not(hasItem(e.getCode()))));
        mockMvc.perform(get("/api/equipment").param("q", e.getCode()).header("Authorization", bearer(supervisor)))
                .andExpect(jsonPath("$[0].active").value(false));
    }

    @Test
    void equipmentCannotBeDeleted() throws Exception {  // TC-NFR-11-5
        User supervisor = createUser(Role.SUPERVISOR);
        Equipment e = saveEquipment(uniqueCode("YRD"), "Yardımcı", EquipmentCategory.AUXILIARY, Criticality.NORMAL);

        mockMvc.perform(delete("/api/equipment/" + e.getId()).header("Authorization", bearer(supervisor)))
                .andExpect(status().isMethodNotAllowed());
        assertThat(equipmentRepository.findById(e.getId())).isPresent();
    }

    @Test
    void equipmentWithOpenWorkOrdersCannotBeDeactivated() throws Exception {  // TC-FR-4-4
        User supervisor = createUser(Role.SUPERVISOR);
        Equipment e = saveEquipment(uniqueCode("CNC"), "CNC", EquipmentCategory.CNC, Criticality.NORMAL);
        fault(e, createUser(Role.OPERATOR), WorkOrderStatus.OPEN, null);

        mockMvc.perform(patch("/api/equipment/" + e.getId() + "/deactivate").header("Authorization", bearer(supervisor)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].code").value("EquipmentOpenWorkOrders"));
    }

    @Test
    void searchByCodeOrNameAndFilterByCategoryAndStatus() throws Exception {  // TC-FR-6-1..4
        User operator = createUser(Role.OPERATOR);
        String tag = "Z" + (System.nanoTime() % 1_000_000);
        Equipment press = saveEquipment(uniqueCode("PRS"), "Pres " + tag, EquipmentCategory.PRESS, Criticality.NORMAL);
        Equipment cnc = saveEquipment(uniqueCode("CNC"), "Torna " + tag, EquipmentCategory.CNC, Criticality.NORMAL);
        cnc.setStatus(EquipmentStatus.OUT_OF_ORDER);
        equipmentRepository.save(cnc);

        // by name, case-insensitive
        mockMvc.perform(get("/api/equipment").param("q", tag.toLowerCase()).header("Authorization", bearer(operator)))
                .andExpect(jsonPath("$", hasSize(2)));
        // by code
        mockMvc.perform(get("/api/equipment").param("q", press.getCode().toLowerCase())
                        .header("Authorization", bearer(operator)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].code").value(press.getCode()));
        // by category
        mockMvc.perform(get("/api/equipment").param("q", tag).param("category", "CNC")
                        .header("Authorization", bearer(operator)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].code").value(cnc.getCode()));
        // by status
        mockMvc.perform(get("/api/equipment").param("q", tag).param("status", "OUT_OF_ORDER")
                        .header("Authorization", bearer(operator)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("OUT_OF_ORDER"));
        // unknown filter value
        mockMvc.perform(get("/api/equipment").param("category", "SPACESHIP").header("Authorization", bearer(operator)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void detailShowsOpenWorkOrdersAndHistoryWithFindingsAndParts() throws Exception {  // TC-FR-5-3
        User operator = createUser(Role.OPERATOR);
        User technician = createUser(Role.TECHNICIAN);
        Equipment e = saveEquipment(uniqueCode("CNC"), "CNC", EquipmentCategory.CNC, Criticality.NORMAL);

        FaultWorkOrder closed = new FaultWorkOrder(e, operator, "Rulman sesi", "d", ProductionImpact.SLOWED, false);
        closed.setStatus(WorkOrderStatus.CLOSED);
        closed.setPriority(Priority.HIGH);
        closed.setAssignedTechnician(technician);
        closed.setFindings("Rulman aşınmış");
        closed.setActionsTaken("Rulman değiştirildi");
        closed.addPart(new PartUsage("Rulman", "6204", new BigDecimal("2"), "adet"));
        workOrderRepository.save(closed);

        PlannedWorkOrder planned = new PlannedWorkOrder(e, LocalDate.now().plusDays(5));
        planned.setPriority(Priority.MEDIUM);
        workOrderRepository.save(planned);

        mockMvc.perform(get("/api/equipment/" + e.getId()).header("Authorization", bearer(operator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openWorkOrders", hasSize(1)))
                .andExpect(jsonPath("$.openWorkOrders[0].type").value("PLANNED"))
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andExpect(jsonPath("$.history[0].title").value("Rulman sesi"))
                .andExpect(jsonPath("$.history[0].findings").value("Rulman aşınmış"))
                .andExpect(jsonPath("$.history[0].actionsTaken").value("Rulman değiştirildi"))
                .andExpect(jsonPath("$.history[0].technicianName").value(technician.getFullName()))
                .andExpect(jsonPath("$.history[0].parts[0].name").value("Rulman"))
                .andExpect(jsonPath("$.history[0].parts[0].quantity").value(2));
    }

    @Test
    void detailOfUnknownEquipmentReturns404() throws Exception {  // TC-FR-5-4
        mockMvc.perform(get("/api/equipment/999999").header("Authorization", bearer(createUser(Role.OPERATOR))))
                .andExpect(status().isNotFound());
    }

    @Test
    void repeatedFailureCountsOnlyNonRejectedFaultsOfTheLast90Days() throws Exception {  // TC-FR-31-6
        User operator = createUser(Role.OPERATOR);
        Equipment normal = saveEquipment(uniqueCode("CNC"), "Normal", EquipmentCategory.CNC, Criticality.NORMAL);
        Equipment critical = saveEquipment(uniqueCode("CNC"), "Kritik", EquipmentCategory.CNC, Criticality.CRITICAL);

        // normal: 2 counted + 1 rejected + 1 older than 90 days -> 2, not flagged
        fault(normal, operator, WorkOrderStatus.CLOSED, null);
        fault(normal, operator, WorkOrderStatus.OPEN, null);
        fault(normal, operator, WorkOrderStatus.REJECTED, null);
        fault(normal, operator, WorkOrderStatus.CLOSED, LocalDateTime.now().minusDays(91));
        // critical: 2 counted -> flagged
        fault(critical, operator, WorkOrderStatus.CLOSED, null);
        fault(critical, operator, WorkOrderStatus.CLOSED, LocalDateTime.now().minusDays(89));

        mockMvc.perform(get("/api/equipment/" + normal.getId()).header("Authorization", bearer(operator)))
                .andExpect(jsonPath("$.equipment.faultCount90Days").value(2))
                .andExpect(jsonPath("$.equipment.repeatedFailure").value(false));
        mockMvc.perform(get("/api/equipment").param("q", critical.getCode()).header("Authorization", bearer(operator)))
                .andExpect(jsonPath("$[0].faultCount90Days").value(2))
                .andExpect(jsonPath("$[0].repeatedFailure").value(true));
        mockMvc.perform(get("/api/equipment/repeated-failures").header("Authorization", bearer(operator)))
                .andExpect(jsonPath("$[*].code").value(hasItem(critical.getCode())))
                .andExpect(jsonPath("$[*].code").value(not(hasItem(normal.getCode()))));
    }
}
