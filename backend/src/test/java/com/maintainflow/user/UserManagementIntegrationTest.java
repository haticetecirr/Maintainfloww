package com.maintainflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.equipment.EquipmentRepository;
import com.maintainflow.support.IntegrationTest;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.WorkOrderStatus;

/**
 * FR-2, FR-14, NFR-1, NFR-3, NFR-4: user management through the real API and database.
 */
class UserManagementIntegrationTest extends IntegrationTest {

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    private Map<String, Object> newUserBody(String username, Role role, Specialty specialty) {
        Map<String, Object> body = new HashMap<>();
        body.put("username", username);
        body.put("password", "Initial123");
        body.put("fullName", "Yeni Kullanıcı");
        body.put("role", role.name());
        body.put("specialty", specialty == null ? null : specialty.name());
        return body;
    }

    @Test
    void supervisorCreatesUserAndPasswordIsStoredAsBcryptHash() throws Exception {  // TC-FR-2-3, TC-NFR-1-1
        User supervisor = createUser(Role.SUPERVISOR);
        String username = "newtech" + System.nanoTime();

        mockMvc.perform(post("/api/users").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(newUserBody(username, Role.TECHNICIAN, Specialty.ELECTRICAL))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.role").value("TECHNICIAN"))
                .andExpect(jsonPath("$.specialty").value("ELECTRICAL"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        User saved = userRepository.findByUsername(username).orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo("Initial123").startsWith("$2");
        assertThat(passwordEncoder.matches("Initial123", saved.getPasswordHash())).isTrue();
    }

    @Test
    void newUserCanLogIn() throws Exception {  // TC-FR-2-4
        User supervisor = createUser(Role.SUPERVISOR);
        String username = "newop" + System.nanoTime();
        mockMvc.perform(post("/api/users").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(newUserBody(username, Role.OPERATOR, null))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", username, "password", "Initial123"))))
                .andExpect(status().isOk());
    }

    @Test
    void operatorAndTechnicianCannotManageUsers() throws Exception {  // TC-NFR-3-1
        User operator = createUser(Role.OPERATOR);
        User technician = createUser(Role.TECHNICIAN);

        mockMvc.perform(get("/api/users").header("Authorization", bearer(operator)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(post("/api/users").header("Authorization", bearer(technician))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(newUserBody("x" + System.nanoTime(), Role.OPERATOR, null))))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/users/" + operator.getId() + "/deactivate")
                        .header("Authorization", bearer(operator)))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidFieldsReturn400WithFieldErrors() throws Exception {  // TC-NFR-4-3
        User supervisor = createUser(Role.SUPERVISOR);
        Map<String, Object> body = newUserBody("a b", Role.OPERATOR, null);
        body.put("password", "short");
        body.put("fullName", "");

        mockMvc.perform(post("/api/users").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("username")))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("password")))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("fullName")));
    }

    @Test
    void unknownRoleValueReturns400() throws Exception {  // TC-NFR-4-4
        User supervisor = createUser(Role.SUPERVISOR);
        Map<String, Object> body = newUserBody("role" + System.nanoTime(), Role.OPERATOR, null);
        body.put("role", "ADMIN");

        mockMvc.perform(post("/api/users").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void duplicateUsernameReturns400() throws Exception {  // TC-FR-2-5
        User supervisor = createUser(Role.SUPERVISOR);
        User existing = createUser(Role.OPERATOR);

        mockMvc.perform(post("/api/users").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(newUserBody(existing.getUsername(), Role.OPERATOR, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("username"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("Duplicate"));
    }

    @Test
    void technicianWithoutSpecialtyReturns400() throws Exception {  // TC-FR-2-6
        User supervisor = createUser(Role.SUPERVISOR);

        mockMvc.perform(post("/api/users").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(newUserBody("t" + System.nanoTime(), Role.TECHNICIAN, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("specialty"));
    }

    @Test
    void supervisorEditsUser() throws Exception {  // TC-FR-2-7
        User supervisor = createUser(Role.SUPERVISOR);
        User operator = createUser(Role.OPERATOR);

        mockMvc.perform(put("/api/users/" + operator.getId()).header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "Yeni Ad", "role", "TECHNICIAN", "specialty", "MECHANICAL"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Yeni Ad"))
                .andExpect(jsonPath("$.role").value("TECHNICIAN"))
                .andExpect(jsonPath("$.specialty").value("MECHANICAL"));
    }

    @Test
    void editingUnknownUserReturns404() throws Exception {  // TC-FR-2-8
        User supervisor = createUser(Role.SUPERVISOR);

        mockMvc.perform(put("/api/users/999999").header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "Yeni Ad", "role", "OPERATOR"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void deactivatedUserIsKeptButCannotLogIn() throws Exception {  // TC-FR-2-9, TC-NFR-11-1
        User supervisor = createUser(Role.SUPERVISOR);
        User operator = createUser(Role.OPERATOR, "Secret123");

        mockMvc.perform(patch("/api/users/" + operator.getId() + "/deactivate")
                        .header("Authorization", bearer(supervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        assertThat(userRepository.findById(operator.getId())).isPresent();
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", operator.getUsername(), "password", "Secret123"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void supervisorCannotDeactivateOwnAccount() throws Exception {  // TC-FR-2-10
        User supervisor = createUser(Role.SUPERVISOR);

        mockMvc.perform(patch("/api/users/" + supervisor.getId() + "/deactivate")
                        .header("Authorization", bearer(supervisor)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thereIsNoDeleteEndpoint() throws Exception {  // TC-NFR-11-2
        User supervisor = createUser(Role.SUPERVISOR);
        User operator = createUser(Role.OPERATOR);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/users/" + operator.getId()).header("Authorization", bearer(supervisor)))
                .andExpect(status().isMethodNotAllowed());
        assertThat(userRepository.findById(operator.getId())).isPresent();
    }

    @Test
    void passwordResetLetsUserLogInWithNewPasswordOnly() throws Exception {  // TC-FR-2-11
        User supervisor = createUser(Role.SUPERVISOR);
        User operator = createUser(Role.OPERATOR, "OldPassword1");

        mockMvc.perform(put("/api/users/" + operator.getId() + "/password")
                        .header("Authorization", bearer(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("newPassword", "NewPassword1"))))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", operator.getUsername(), "password", "OldPassword1"))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", operator.getUsername(), "password", "NewPassword1"))))
                .andExpect(status().isOk());
    }

    @Test
    void techniciansListShowsSpecialtyAndOpenWorkOrderCount() throws Exception {  // TC-FR-14-1
        User supervisor = createUser(Role.SUPERVISOR);
        User technician = createUser(Role.TECHNICIAN);
        User reporter = createUser(Role.OPERATOR);
        Equipment equipment = equipmentRepository.save(new Equipment("TST-" + System.nanoTime(), "Test makinesi",
                EquipmentCategory.CNC, "Hall A", Criticality.NORMAL, 30));

        FaultWorkOrder assigned = new FaultWorkOrder(equipment, reporter, "Fault", "Desc",
                ProductionImpact.SLOWED, false);
        assigned.setPriority(Priority.HIGH);
        assigned.setAssignedTechnician(technician);
        assigned.setStatus(WorkOrderStatus.ASSIGNED);
        workOrderRepository.save(assigned);

        FaultWorkOrder closed = new FaultWorkOrder(equipment, reporter, "Old fault", "Desc",
                ProductionImpact.NO_IMPACT, false);
        closed.setPriority(Priority.LOW);
        closed.setAssignedTechnician(technician);
        closed.setStatus(WorkOrderStatus.CLOSED);
        workOrderRepository.save(closed);

        mockMvc.perform(get("/api/users/technicians").header("Authorization", bearer(supervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + technician.getId() + ")].specialty").value("MECHANICAL"))
                .andExpect(jsonPath("$[?(@.id == " + technician.getId() + ")].openWorkOrderCount").value(1));
    }
}
