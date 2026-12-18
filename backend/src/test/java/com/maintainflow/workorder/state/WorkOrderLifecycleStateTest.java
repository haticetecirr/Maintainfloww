package com.maintainflow.workorder.state;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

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
import com.maintainflow.workorder.PartUsage;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrderStatus;

/**
 * FR-17, FR-18 and FR-21: the lifecycle transitions of the State pattern (module 4).
 * Each allowed transition is checked with the right person, the wrong person and a missing reason;
 * every other action is refused and the work order does not change.
 */
class WorkOrderLifecycleStateTest {

    private final WorkOrderStateRegistry registry = new WorkOrderStateRegistry(List.of(
            new OpenState(), new AssignedState(), new InProgressState(), new OnHoldState(),
            new CompletedState(), new ClosedState(), new RejectedState()));

    private final Equipment equipment = new Equipment("KNV-01", "Konveyör", EquipmentCategory.CONVEYOR, "Hol",
            Criticality.NORMAL, 30);
    private final User supervisor = user(1L, Role.SUPERVISOR);
    private final User tech1 = user(2L, Role.TECHNICIAN);
    private final User tech2 = user(3L, Role.TECHNICIAN);
    private final User operator = user(4L, Role.OPERATOR);

    /** The seven lifecycle actions of module 4, by name. */
    private static final Map<String, BiConsumer<WorkOrderState, TransitionContext>> ACTIONS = Map.of(
            "start", WorkOrderState::start,
            "hold", WorkOrderState::hold,
            "resume", WorkOrderState::resume,
            "complete", WorkOrderState::complete,
            "close", WorkOrderState::close,
            "sendBack", WorkOrderState::sendBack,
            "reopen", WorkOrderState::reopen);

    /** FR-17 table: the statuses in which each action is allowed. */
    private static final Map<String, WorkOrderStatus> ALLOWED_IN = Map.of(
            "start", WorkOrderStatus.ASSIGNED,
            "hold", WorkOrderStatus.IN_PROGRESS,
            "resume", WorkOrderStatus.ON_HOLD,
            "complete", WorkOrderStatus.IN_PROGRESS,
            "close", WorkOrderStatus.COMPLETED,
            "sendBack", WorkOrderStatus.COMPLETED,
            "reopen", WorkOrderStatus.CLOSED);

    private static User user(Long id, Role role) {
        User u = new User("u" + id, "hash", "User " + id, role, role == Role.TECHNICIAN ? Specialty.MECHANICAL : null);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private FaultWorkOrder wo(WorkOrderStatus status) {
        FaultWorkOrder wo = new FaultWorkOrder(equipment, operator, "Bant kayıyor", "Açıklama",
                ProductionImpact.SLOWED, false);
        wo.setStatus(status);
        wo.setAssignedTechnician(tech1);
        return wo;
    }

    private void act(String action, FaultWorkOrder wo, User actor, String reason) {
        ACTIONS.get(action).accept(registry.stateOf(wo.getStatus()), TransitionContext.of(wo, actor, reason));
    }

    private static void fillWorkRecord(FaultWorkOrder wo, boolean withPart) {
        wo.updateWorkRecord("Rulman aşınmış", "Rulman değiştirildi", "Deneme yapıldı, sorun yok", !withPart,
                withPart ? List.of(new PartUsage("Rulman 6204", "RLM-6204", BigDecimal.ONE, "adet")) : List.of());
    }

    @Test
    void assignedToInProgressByTheAssignedTechnician() {  // TC-FR-17-3
        FaultWorkOrder wo = wo(WorkOrderStatus.ASSIGNED);
        act("start", wo, tech1, null);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.IN_PROGRESS);
    }

    @Test
    void onlyTheAssignedTechnicianStartsResumesAndCompletes() {  // TC-FR-17-4
        for (String action : List.of("start", "resume", "complete")) {
            for (User other : List.of(tech2, supervisor, operator)) {
                FaultWorkOrder wo = wo(ALLOWED_IN.get(action));
                fillWorkRecord(wo, true);
                assertThatThrownBy(() -> act(action, wo, other, null)).isInstanceOf(ForbiddenException.class);
                assertThat(wo.getStatus()).isEqualTo(ALLOWED_IN.get(action));
            }
        }
    }

    @Test
    void technicianPutsOnHoldWithReasonAndResumes() {  // TC-FR-17-5
        FaultWorkOrder wo = wo(WorkOrderStatus.IN_PROGRESS);
        assertThatThrownBy(() -> act("hold", wo, tech1, " "))
                .isInstanceOf(ValidationException.class)
                .extracting("field").isEqualTo("reason");
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.IN_PROGRESS);

        act("hold", wo, tech1, "Parça bekleniyor");
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.ON_HOLD);
        act("resume", wo, tech1, null);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.IN_PROGRESS);
    }

    @Test
    void completeNeedsFindingsActionsNoteAndParts() {  // TC-FR-21-1
        FaultWorkOrder wo = wo(WorkOrderStatus.IN_PROGRESS);
        assertThatThrownBy(() -> act("complete", wo, tech1, null))
                .isInstanceOf(ValidationException.class)
                .extracting("field").isEqualTo("findings");

        wo.updateWorkRecord("Rulman aşınmış", null, null, false, List.of());
        assertThatThrownBy(() -> act("complete", wo, tech1, null)).extracting("field").isEqualTo("actionsTaken");

        wo.updateWorkRecord("Rulman aşınmış", "Rulman değiştirildi", "  ", false, List.of());
        assertThatThrownBy(() -> act("complete", wo, tech1, null)).extracting("field").isEqualTo("completionNote");

        wo.updateWorkRecord("Rulman aşınmış", "Rulman değiştirildi", "Sorun yok", false, List.of());
        assertThatThrownBy(() -> act("complete", wo, tech1, null))
                .isInstanceOf(ValidationException.class)
                .extracting("rule").isEqualTo("PartsRequired");
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.IN_PROGRESS);
        assertThat(wo.getCompletedAt()).isNull();
    }

    @Test
    void completeWithAPartOrWithNoPartsUsed() {  // TC-FR-21-2
        for (boolean withPart : List.of(true, false)) {
            FaultWorkOrder wo = wo(WorkOrderStatus.IN_PROGRESS);
            fillWorkRecord(wo, withPart);
            act("complete", wo, tech1, null);
            assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.COMPLETED);
            assertThat(wo.getCompletedAt()).isNotNull();
        }
    }

    @Test
    void partsAndNoPartsUsedTogetherAreRefused() {  // TC-FR-20-1
        FaultWorkOrder wo = wo(WorkOrderStatus.IN_PROGRESS);
        assertThatThrownBy(() -> wo.updateWorkRecord("a", "b", "c", true,
                List.of(new PartUsage("Kayış", null, BigDecimal.ONE, "adet"))))
                .isInstanceOf(ValidationException.class)
                .extracting("rule").isEqualTo("PartsConflict");
    }

    @Test
    void workRecordIsTrimmedAndPartsAreReplaced() {  // TC-FR-20-2
        FaultWorkOrder wo = wo(WorkOrderStatus.IN_PROGRESS);
        wo.updateWorkRecord("  Bulgu  ", "", null, false,
                List.of(new PartUsage("Kayış", null, BigDecimal.ONE, "adet"),
                        new PartUsage("Vida", "M8", new BigDecimal("4"), "adet")));
        wo.updateWorkRecord("  Bulgu  ", "", null, false,
                List.of(new PartUsage("Kayış", null, BigDecimal.ONE, "adet")));
        assertThat(wo.getFindings()).isEqualTo("Bulgu");
        assertThat(wo.getActionsTaken()).isNull();
        assertThat(wo.getParts()).hasSize(1);
        assertThat(wo.getParts().get(0).getWorkOrder()).isSameAs(wo);
    }

    @Test
    void supervisorClosesACompletedWorkOrder() {  // TC-FR-17-6
        FaultWorkOrder wo = wo(WorkOrderStatus.COMPLETED);
        assertThatThrownBy(() -> act("close", wo, tech1, null)).isInstanceOf(ForbiddenException.class);
        act("close", wo, supervisor, null);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.CLOSED);
        assertThat(wo.getClosedAt()).isNotNull();
    }

    @Test
    void supervisorSendsBackWithReasonAndTheWorkRecordIsKept() {  // TC-FR-17-7
        FaultWorkOrder wo = wo(WorkOrderStatus.IN_PROGRESS);
        fillWorkRecord(wo, true);
        act("complete", wo, tech1, null);

        assertThatThrownBy(() -> act("sendBack", wo, supervisor, null)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> act("sendBack", wo, tech1, "x")).isInstanceOf(ForbiddenException.class);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.COMPLETED);

        act("sendBack", wo, supervisor, "Bant hâlâ kayıyor");
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.IN_PROGRESS);
        assertThat(wo.getCompletedAt()).isNull();
        assertThat(wo.getFindings()).isEqualTo("Rulman aşınmış");
        assertThat(wo.getParts()).hasSize(1);
    }

    @Test
    void reopenNeedsReasonAndReturnsToTheSameTechnician() {  // TC-FR-18-1
        FaultWorkOrder wo = wo(WorkOrderStatus.CLOSED);
        assertThatThrownBy(() -> act("reopen", wo, supervisor, "")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> act("reopen", wo, tech1, "x")).isInstanceOf(ForbiddenException.class);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.CLOSED);
        assertThat(wo.getReopenCount()).isZero();

        act("reopen", wo, supervisor, "Arıza tekrarladı");
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.ASSIGNED);
        assertThat(wo.getAssignedTechnician()).isSameAs(tech1);
        assertThat(wo.getReopenCount()).isEqualTo(1);
        assertThat(wo.getClosedAt()).isNull();

        act("start", wo, tech1, null);
        fillWorkRecord(wo, false);
        act("complete", wo, tech1, null);
        act("close", wo, supervisor, null);
        act("reopen", wo, supervisor, "Yine tekrarladı");
        assertThat(wo.getReopenCount()).isEqualTo(2);
    }

    @Test
    void everyActionOutsideTheTableIsRefusedAndNothingChanges() {  // TC-FR-17-8 invalid transitions
        int refused = 0;
        for (Map.Entry<String, BiConsumer<WorkOrderState, TransitionContext>> action : ACTIONS.entrySet()) {
            for (WorkOrderStatus status : WorkOrderStatus.values()) {
                if (status == ALLOWED_IN.get(action.getKey())) {
                    continue;
                }
                FaultWorkOrder wo = wo(status);
                fillWorkRecord(wo, true);
                assertThatThrownBy(() -> action.getValue().accept(registry.stateOf(status),
                        TransitionContext.of(wo, supervisor, "Gerekçe")))
                        .as("%s in %s", action.getKey(), status)
                        .isInstanceOf(InvalidTransitionException.class);
                assertThat(wo.getStatus()).isEqualTo(status);
                assertThat(wo.getReopenCount()).isZero();
                refused++;
            }
        }
        assertThat(refused).isEqualTo(7 * 6);
    }

    @Test
    void rejectedAndClosedAreFinalForTheTechnician() {  // TC-FR-17-9
        for (WorkOrderStatus status : List.of(WorkOrderStatus.REJECTED, WorkOrderStatus.CLOSED)) {
            for (String action : List.of("start", "resume", "complete", "hold")) {
                FaultWorkOrder wo = wo(status);
                assertThatThrownBy(() -> act(action, wo, tech1, "x")).isInstanceOf(InvalidTransitionException.class);
            }
        }
    }
}
