package com.maintainflow.workorder.state;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.maintainflow.common.exception.ForbiddenException;
import com.maintainflow.common.exception.InvalidTransitionException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.user.Role;
import com.maintainflow.user.Specialty;
import com.maintainflow.user.User;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderStatus;

/**
 * FR-14 to FR-17: the review and assignment transitions of the State pattern (SDD Section 5.1).
 * Every action that is not in the FR-17 table is refused and nothing changes.
 */
class WorkOrderStateTest {

    private final WorkOrderStateRegistry registry = new WorkOrderStateRegistry(List.of(
            new OpenState(), new AssignedState(), new InProgressState(), new OnHoldState(),
            new CompletedState(), new ClosedState(), new RejectedState()));

    private final Equipment equipment = new Equipment("PRS-01", "Pres", EquipmentCategory.PRESS, "Hol",
            Criticality.NORMAL, 30);
    private final User supervisor = user(1L, Role.SUPERVISOR);
    private final User tech1 = user(2L, Role.TECHNICIAN);
    private final User tech2 = user(3L, Role.TECHNICIAN);

    private static User user(Long id, Role role) {
        User u = new User("u" + id, "hash", "User " + id, role, role == Role.TECHNICIAN ? Specialty.MECHANICAL : null);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private FaultWorkOrder fault(WorkOrderStatus status, User technician) {
        FaultWorkOrder wo = new FaultWorkOrder(equipment, user(9L, Role.OPERATOR), "Arıza", "Açıklama",
                ProductionImpact.SLOWED, false);
        wo.setStatus(status);
        wo.setAssignedTechnician(technician);
        return wo;
    }

    private void assign(WorkOrder wo, User technician, String reason) {
        registry.stateOf(wo.getStatus()).assign(new TransitionContext(wo, supervisor, reason, technician));
    }

    @Test
    void registryHasOneStateForEveryStatus() {
        for (WorkOrderStatus status : WorkOrderStatus.values()) {
            assertThat(registry.stateOf(status).status()).isEqualTo(status);
        }
    }

    @Test
    void openToAssignedWithTechnician() {  // TC-FR-14-3
        FaultWorkOrder wo = fault(WorkOrderStatus.OPEN, null);
        assign(wo, tech1, null);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.ASSIGNED);
        assertThat(wo.getAssignedTechnician()).isSameAs(tech1);
    }

    @Test
    void assignWithoutTechnicianIsRefused() {
        FaultWorkOrder wo = fault(WorkOrderStatus.OPEN, null);
        assertThatThrownBy(() -> assign(wo, null, null)).isInstanceOf(ValidationException.class);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.OPEN);
    }

    @Test
    void reassignFromAssignedInProgressAndOnHoldNeedsReasonAndGoesBackToAssigned() {  // TC-FR-15-1
        for (WorkOrderStatus status : List.of(WorkOrderStatus.ASSIGNED, WorkOrderStatus.IN_PROGRESS,
                WorkOrderStatus.ON_HOLD)) {
            FaultWorkOrder wo = fault(status, tech1);
            assign(wo, tech2, "Teknisyen izinli");
            assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.ASSIGNED);
            assertThat(wo.getAssignedTechnician()).isSameAs(tech2);
        }
    }

    @Test
    void reassignWithoutReasonIsRefusedAndNothingChanges() {  // TC-FR-15-2
        FaultWorkOrder wo = fault(WorkOrderStatus.IN_PROGRESS, tech1);
        assertThatThrownBy(() -> assign(wo, tech2, "  "))
                .isInstanceOf(ValidationException.class)
                .extracting("field").isEqualTo("reason");
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.IN_PROGRESS);
        assertThat(wo.getAssignedTechnician()).isSameAs(tech1);
    }

    @Test
    void reassignToTheSameTechnicianIsRefused() {
        FaultWorkOrder wo = fault(WorkOrderStatus.ASSIGNED, tech1);
        assertThatThrownBy(() -> assign(wo, tech1, "Neden"))
                .isInstanceOf(ValidationException.class)
                .extracting("rule").isEqualTo("SameTechnician");
    }

    @Test
    void assignIsRefusedForCompletedClosedAndRejected() {  // TC-FR-17-1 invalid transitions
        for (WorkOrderStatus status : List.of(WorkOrderStatus.COMPLETED, WorkOrderStatus.CLOSED,
                WorkOrderStatus.REJECTED)) {
            FaultWorkOrder wo = fault(status, tech1);
            assertThatThrownBy(() -> assign(wo, tech2, "Neden")).isInstanceOf(InvalidTransitionException.class);
            assertThat(wo.getStatus()).isEqualTo(status);
            assertThat(wo.getAssignedTechnician()).isSameAs(tech1);
        }
    }

    @Test
    void openToRejectedNeedsReason() {  // TC-FR-16-1, TC-FR-16-2
        FaultWorkOrder wo = fault(WorkOrderStatus.OPEN, null);
        assertThatThrownBy(() -> registry.stateOf(WorkOrderStatus.OPEN).reject(TransitionContext.of(wo, supervisor, null)))
                .isInstanceOf(ValidationException.class);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.OPEN);

        registry.stateOf(WorkOrderStatus.OPEN).reject(TransitionContext.of(wo, supervisor, "Mükerrer kayıt"));
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.REJECTED);
    }

    @Test
    void onlyOpenReportsCanBeRejected() {  // TC-FR-16-3
        for (WorkOrderStatus status : WorkOrderStatus.values()) {
            if (status == WorkOrderStatus.OPEN) {
                continue;
            }
            FaultWorkOrder wo = fault(status, tech1);
            assertThatThrownBy(() -> registry.stateOf(status).reject(TransitionContext.of(wo, supervisor, "Neden")))
                    .isInstanceOf(InvalidTransitionException.class);
            assertThat(wo.getStatus()).isEqualTo(status);
        }
    }

    @Test
    void rejectedIsFinal() {
        FaultWorkOrder wo = fault(WorkOrderStatus.REJECTED, null);
        WorkOrderState state = registry.stateOf(WorkOrderStatus.REJECTED);
        assertThatThrownBy(() -> state.assign(new TransitionContext(wo, supervisor, "x", tech1)))
                .isInstanceOf(InvalidTransitionException.class);
        assertThatThrownBy(() -> state.hold(TransitionContext.of(wo, supervisor, "x")))
                .isInstanceOf(InvalidTransitionException.class);
    }

    @Test
    void inProgressToOnHoldBySupervisorOrAssignedTechnicianWithReason() {  // TC-FR-26-1 (hold part)
        PlannedWorkOrder pm = new PlannedWorkOrder(equipment, java.time.LocalDate.now());
        pm.setStatus(WorkOrderStatus.IN_PROGRESS);
        pm.setAssignedTechnician(tech1);

        assertThatThrownBy(() -> registry.stateOf(WorkOrderStatus.IN_PROGRESS)
                .hold(TransitionContext.of(pm, tech2, "Parça bekleniyor")))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> registry.stateOf(WorkOrderStatus.IN_PROGRESS)
                .hold(TransitionContext.of(pm, supervisor, "")))
                .isInstanceOf(ValidationException.class);
        assertThat(pm.getStatus()).isEqualTo(WorkOrderStatus.IN_PROGRESS);

        registry.stateOf(WorkOrderStatus.IN_PROGRESS).hold(TransitionContext.of(pm, supervisor, "Acil arıza"));
        assertThat(pm.getStatus()).isEqualTo(WorkOrderStatus.ON_HOLD);
    }

    @Test
    void holdIsRefusedOutsideInProgress() {
        FaultWorkOrder wo = fault(WorkOrderStatus.ASSIGNED, tech1);
        assertThatThrownBy(() -> registry.stateOf(WorkOrderStatus.ASSIGNED).hold(TransitionContext.of(wo, supervisor, "x")))
                .isInstanceOf(InvalidTransitionException.class);
    }
}
