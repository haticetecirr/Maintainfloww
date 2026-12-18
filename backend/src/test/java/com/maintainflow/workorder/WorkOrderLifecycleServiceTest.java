package com.maintainflow.workorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import com.maintainflow.common.exception.ConcurrentModificationException;
import com.maintainflow.common.exception.ForbiddenException;
import com.maintainflow.common.exception.InvalidTransitionException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.equipment.EquipmentService;
import com.maintainflow.file.PhotoStorageService;
import com.maintainflow.security.CurrentUser;
import com.maintainflow.user.Role;
import com.maintainflow.user.Specialty;
import com.maintainflow.user.User;
import com.maintainflow.user.UserRepository;
import com.maintainflow.workorder.WorkOrderService.LifecycleAction;
import com.maintainflow.workorder.dto.PartRequest;
import com.maintainflow.workorder.dto.StatusChangeRequest;
import com.maintainflow.workorder.dto.WorkOrderDetailResponse;
import com.maintainflow.workorder.dto.WorkRecordRequest;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;
import com.maintainflow.workorder.factory.WorkOrderFactory;
import com.maintainflow.workorder.priority.ImpactBasedPriorityStrategy;
import com.maintainflow.workorder.state.AssignedState;
import com.maintainflow.workorder.state.ClosedState;
import com.maintainflow.workorder.state.CompletedState;
import com.maintainflow.workorder.state.InProgressState;
import com.maintainflow.workorder.state.OnHoldState;
import com.maintainflow.workorder.state.OpenState;
import com.maintainflow.workorder.state.RejectedState;
import com.maintainflow.workorder.state.WorkOrderStateRegistry;

/**
 * Unit tests of the module 4 service rules with Mockito (no database): lifecycle actions, events
 * for the audit log (Observer), the work record and NFR-12. The real State classes are used.
 */
class WorkOrderLifecycleServiceTest {

    private WorkOrderRepository workOrders;
    private CurrentUser currentUser;
    private ApplicationEventPublisher events;
    private WorkOrderService service;

    private final Equipment equipment = equipment();
    private final User supervisor = user(1L, Role.SUPERVISOR);
    private final User operator = user(2L, Role.OPERATOR);
    private final User tech1 = user(3L, Role.TECHNICIAN);
    private final User tech2 = user(4L, Role.TECHNICIAN);

    @BeforeEach
    void setUp() {
        workOrders = mock(WorkOrderRepository.class);
        currentUser = mock(CurrentUser.class);
        events = mock(ApplicationEventPublisher.class);
        ImpactBasedPriorityStrategy strategy = new ImpactBasedPriorityStrategy();
        WorkOrderStateRegistry states = new WorkOrderStateRegistry(List.of(new OpenState(), new AssignedState(),
                new InProgressState(), new OnHoldState(), new CompletedState(), new ClosedState(), new RejectedState()));
        service = new WorkOrderService(workOrders, mock(UserRepository.class), mock(EquipmentService.class),
                new WorkOrderFactory(strategy), strategy, states, mock(PhotoStorageService.class), currentUser, events);
        actAs(tech1);
    }

    private static User user(Long id, Role role) {
        User u = new User("u" + id, "hash", "User " + id, role, role == Role.TECHNICIAN ? Specialty.MECHANICAL : null);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private static Equipment equipment() {
        Equipment e = new Equipment("KNV-01", "Konveyör Hattı 1", EquipmentCategory.CONVEYOR, "Montaj Holü",
                Criticality.NORMAL, 120);
        ReflectionTestUtils.setField(e, "id", 10L);
        return e;
    }

    private void actAs(User user) {
        when(currentUser.get()).thenReturn(user);
        when(currentUser.id()).thenReturn(user.getId());
        when(currentUser.hasRole(any())).thenAnswer(inv -> inv.getArgument(0) == user.getRole());
    }

    private FaultWorkOrder wo(Long id, WorkOrderStatus status) {
        FaultWorkOrder wo = new FaultWorkOrder(equipment, operator, "Bant kayıyor", "Açıklama",
                ProductionImpact.SLOWED, false);
        ReflectionTestUtils.setField(wo, "id", id);
        wo.setStatus(status);
        wo.setPriority(Priority.MEDIUM);
        wo.setTargetDate(wo.getCreatedAt().plusDays(7));
        wo.setAssignedTechnician(tech1);
        when(workOrders.findById(id)).thenReturn(Optional.of(wo));
        return wo;
    }

    private static StatusChangeRequest request(String reason) {
        return new StatusChangeRequest(reason, 0L);
    }

    private WorkOrderEvent publishedEvent() {
        ArgumentCaptor<WorkOrderEvent> captor = ArgumentCaptor.forClass(WorkOrderEvent.class);
        verify(events).publishEvent(captor.capture());
        return captor.getValue();
    }

    private static WorkRecordRequest record(boolean noParts, List<PartRequest> parts) {
        return new WorkRecordRequest(" Rulman aşınmış ", "Rulman değiştirildi", "Deneme yapıldı", noParts, parts, 0L);
    }

    @Test
    void startPublishesStatusChangedWithOldAndNewStatus() {  // TC-FR-32-1 (event for the audit log)
        FaultWorkOrder wo = wo(1L, WorkOrderStatus.ASSIGNED);
        var result = service.changeStatus(1L, LifecycleAction.START, request(null));

        assertThat(result.status()).isEqualTo(WorkOrderStatus.IN_PROGRESS);
        WorkOrderEvent event = publishedEvent();
        assertThat(event.type()).isEqualTo(WorkOrderEventType.STATUS_CHANGED);
        assertThat(event.workOrder()).isSameAs(wo);
        assertThat(event.actor()).isSameAs(tech1);
        assertThat(event.oldValue()).isEqualTo(WorkOrderStatus.ASSIGNED);
        assertThat(event.newValue()).isEqualTo(WorkOrderStatus.IN_PROGRESS);
        assertThat(event.reason()).isNull();
    }

    @Test
    void holdStoresTheTrimmedReasonInTheEvent() {  // TC-FR-32-2
        wo(1L, WorkOrderStatus.IN_PROGRESS);
        service.changeStatus(1L, LifecycleAction.HOLD, request("  Parça bekleniyor  "));
        assertThat(publishedEvent().reason()).isEqualTo("Parça bekleniyor");
    }

    @Test
    void refusedActionPublishesNoEvent() {  // TC-FR-17-10
        FaultWorkOrder wo = wo(1L, WorkOrderStatus.ASSIGNED);
        assertThatThrownBy(() -> service.changeStatus(1L, LifecycleAction.COMPLETE, request(null)))
                .isInstanceOf(InvalidTransitionException.class);
        actAs(tech2);
        assertThatThrownBy(() -> service.changeStatus(1L, LifecycleAction.START, request(null)))
                .isInstanceOf(ForbiddenException.class);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.ASSIGNED);
        verify(events, never()).publishEvent(any());
    }

    @Test
    void staleVersionIsRefused() {  // TC-NFR-12-3
        FaultWorkOrder wo = wo(1L, WorkOrderStatus.ASSIGNED);
        ReflectionTestUtils.setField(wo, "version", 3L);
        assertThatThrownBy(() -> service.changeStatus(1L, LifecycleAction.START, new StatusChangeRequest(null, 2L)))
                .isInstanceOf(ConcurrentModificationException.class);
        assertThatThrownBy(() -> service.saveWorkRecord(1L, record(true, null)))
                .isInstanceOf(ConcurrentModificationException.class);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.ASSIGNED);
        assertThat(wo.getFindings()).isNull();
    }

    @Test
    void reopenPublishesReopenedAndGivesANewTargetDate() {  // TC-FR-18-2
        FaultWorkOrder wo = wo(1L, WorkOrderStatus.CLOSED);
        wo.setTargetDate(LocalDateTime.now().minusDays(20));
        wo.setOverdueNotified(true);
        actAs(supervisor);

        var result = service.changeStatus(1L, LifecycleAction.REOPEN, request("Arıza tekrarladı"));

        assertThat(result.status()).isEqualTo(WorkOrderStatus.ASSIGNED);
        assertThat(result.reopenCount()).isEqualTo(1);
        assertThat(result.technicianId()).isEqualTo(tech1.getId());
        assertThat(result.overdue()).isFalse();
        assertThat(wo.getTargetDate()).isAfter(LocalDateTime.now().plusDays(6));
        assertThat(wo.isOverdueNotified()).isFalse();
        WorkOrderEvent event = publishedEvent();
        assertThat(event.type()).isEqualTo(WorkOrderEventType.REOPENED);
        assertThat(event.oldValue()).isEqualTo(WorkOrderStatus.CLOSED);
        assertThat(event.newValue()).isEqualTo(WorkOrderStatus.ASSIGNED);
        assertThat(event.reason()).isEqualTo("Arıza tekrarladı");
    }

    @Test
    void technicianSavesWorkRecordWithParts() {  // TC-FR-20-3
        FaultWorkOrder wo = wo(1L, WorkOrderStatus.IN_PROGRESS);
        WorkOrderDetailResponse detail = service.saveWorkRecord(1L, record(false, List.of(
                new PartRequest(" Rulman 6204 ", " ", new BigDecimal("2"), " adet "))));

        assertThat(wo.getFindings()).isEqualTo("Rulman aşınmış");
        assertThat(wo.getParts()).hasSize(1);
        assertThat(wo.getParts().get(0).getName()).isEqualTo("Rulman 6204");
        assertThat(wo.getParts().get(0).getCode()).isNull();
        assertThat(wo.getParts().get(0).getUnit()).isEqualTo("adet");
        assertThat(detail.workRecord().parts()).hasSize(1);
        assertThat(detail.workRecord().findings()).isEqualTo("Rulman aşınmış");
        verify(events, never()).publishEvent(any());
    }

    @Test
    void draftCanBeSavedBeforeStartAndOnHoldButNotAfterCompletion() {  // TC-FR-20-4
        for (WorkOrderStatus status : List.of(WorkOrderStatus.ASSIGNED, WorkOrderStatus.ON_HOLD)) {
            FaultWorkOrder wo = wo(1L, status);
            service.saveWorkRecord(1L, new WorkRecordRequest("Taslak", null, null, false, null, 0L));
            assertThat(wo.getFindings()).isEqualTo("Taslak");
        }
        for (WorkOrderStatus status : List.of(WorkOrderStatus.COMPLETED, WorkOrderStatus.CLOSED)) {
            wo(1L, status);
            assertThatThrownBy(() -> service.saveWorkRecord(1L, record(true, null)))
                    .isInstanceOf(InvalidTransitionException.class);
        }
    }

    @Test
    void onlyTheAssignedTechnicianSavesTheWorkRecord() {  // TC-FR-20-5
        FaultWorkOrder wo = wo(1L, WorkOrderStatus.IN_PROGRESS);
        for (User other : List.of(tech2, supervisor, operator)) {
            actAs(other);
            assertThatThrownBy(() -> service.saveWorkRecord(1L, record(true, null)))
                    .isInstanceOf(ForbiddenException.class);
        }
        assertThat(wo.getFindings()).isNull();
    }

    @Test
    void partsWithNoPartsUsedAreRefused() {  // TC-FR-20-6
        wo(1L, WorkOrderStatus.IN_PROGRESS);
        assertThatThrownBy(() -> service.saveWorkRecord(1L, record(true, List.of(
                new PartRequest("Kayış", null, BigDecimal.ONE, "adet")))))
                .isInstanceOf(ValidationException.class)
                .extracting("rule").isEqualTo("PartsConflict");
    }

    @Test
    void completeAfterSavingTheRecordAndCloseBySupervisor() {  // TC-FR-21-3
        FaultWorkOrder wo = wo(1L, WorkOrderStatus.IN_PROGRESS);
        assertThatThrownBy(() -> service.changeStatus(1L, LifecycleAction.COMPLETE, request(null)))
                .isInstanceOf(ValidationException.class);

        service.saveWorkRecord(1L, record(true, null));
        service.changeStatus(1L, LifecycleAction.COMPLETE, request(null));
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.COMPLETED);

        actAs(supervisor);
        service.changeStatus(1L, LifecycleAction.CLOSE, request(null));
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.CLOSED);
        assertThat(wo.getClosedAt()).isNotNull();
    }
}
