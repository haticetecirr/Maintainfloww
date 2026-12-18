package com.maintainflow.workorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.maintainflow.common.exception.PmConflictException;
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
import com.maintainflow.workorder.dto.AssignRequest;
import com.maintainflow.workorder.dto.FaultReportRequest;
import com.maintainflow.workorder.dto.PmConflictDetails;
import com.maintainflow.workorder.dto.PriorityChangeRequest;
import com.maintainflow.workorder.dto.RejectRequest;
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
 * Unit tests of the module 3 service rules with Mockito (no database): FR-7, FR-10, FR-12 to FR-16,
 * FR-26 and NFR-12. The real Strategy, Factory and State classes are used.
 */
class WorkOrderServiceTest {

    private WorkOrderRepository workOrders;
    private UserRepository users;
    private EquipmentService equipmentService;
    private CurrentUser currentUser;
    private ApplicationEventPublisher events;
    private WorkOrderService service;

    private final Equipment equipment = equipment(10L, Criticality.NORMAL);
    private final User supervisor = user(1L, Role.SUPERVISOR);
    private final User operator = user(2L, Role.OPERATOR);
    private final User tech1 = user(3L, Role.TECHNICIAN);
    private final User tech2 = user(4L, Role.TECHNICIAN);

    @BeforeEach
    void setUp() {
        workOrders = mock(WorkOrderRepository.class);
        users = mock(UserRepository.class);
        equipmentService = mock(EquipmentService.class);
        currentUser = mock(CurrentUser.class);
        events = mock(ApplicationEventPublisher.class);
        ImpactBasedPriorityStrategy strategy = new ImpactBasedPriorityStrategy();
        WorkOrderStateRegistry states = new WorkOrderStateRegistry(List.of(new OpenState(), new AssignedState(),
                new InProgressState(), new OnHoldState(), new CompletedState(), new ClosedState(), new RejectedState()));
        service = new WorkOrderService(workOrders, users, equipmentService, new WorkOrderFactory(strategy), strategy,
                states, mock(PhotoStorageService.class), currentUser, events);

        for (User u : List.of(supervisor, operator, tech1, tech2)) {
            when(users.findById(u.getId())).thenReturn(Optional.of(u));
        }
        actAs(supervisor);
    }

    private static User user(Long id, Role role) {
        User u = new User("u" + id, "hash", "User " + id, role, role == Role.TECHNICIAN ? Specialty.ELECTRICAL : null);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private static Equipment equipment(Long id, Criticality criticality) {
        Equipment e = new Equipment("KRB-0" + id, "Kaynak Robotu", EquipmentCategory.WELDING_ROBOT, "Kaynak Hattı",
                criticality, 30);
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }

    private void actAs(User user) {
        when(currentUser.get()).thenReturn(user);
        when(currentUser.id()).thenReturn(user.getId());
        when(currentUser.hasRole(any())).thenAnswer(inv -> inv.getArgument(0) == user.getRole());
    }

    private FaultWorkOrder fault(Long id, WorkOrderStatus status, Priority priority, User technician) {
        FaultWorkOrder wo = new FaultWorkOrder(equipment, operator, "Arıza", "Açıklama", ProductionImpact.STOPPED, false);
        ReflectionTestUtils.setField(wo, "id", id);
        wo.setStatus(status);
        wo.setPriority(priority);
        wo.setAssignedTechnician(technician);
        when(workOrders.findById(id)).thenReturn(Optional.of(wo));
        return wo;
    }

    private List<WorkOrderEvent> publishedEvents(int count) {
        ArgumentCaptor<WorkOrderEvent> captor = ArgumentCaptor.forClass(WorkOrderEvent.class);
        verify(events, org.mockito.Mockito.times(count)).publishEvent(captor.capture());
        return captor.getAllValues();
    }

    @Test
    void reportOnInactiveEquipmentIsRefused() {  // TC-FR-4-5: inactive equipment is hidden from new reports
        Equipment inactive = equipment(11L, Criticality.NORMAL);
        inactive.deactivate();
        when(equipmentService.getById(11L)).thenReturn(inactive);
        actAs(operator);

        assertThatThrownBy(() -> service.reportFault(
                new FaultReportRequest(11L, "Başlık", "Açıklama", ProductionImpact.NO_IMPACT, false), null))
                .isInstanceOf(ValidationException.class)
                .extracting("rule").isEqualTo("InactiveEquipment");
        verify(workOrders, never()).save(any());
    }

    @Test
    void reportRecordsReporterAndPublishesCreated() {  // TC-FR-7-2, TC-FR-11-2
        when(equipmentService.getById(10L)).thenReturn(equipment);
        actAs(operator);

        var result = service.reportFault(
                new FaultReportRequest(10L, "Robot durdu", "Hata kodu E-21", ProductionImpact.STOPPED, false), null);

        assertThat(result.status()).isEqualTo(WorkOrderStatus.OPEN);
        assertThat(result.priority()).isEqualTo(Priority.URGENT);
        assertThat(result.reporterId()).isEqualTo(operator.getId());
        WorkOrderEvent event = publishedEvents(1).get(0);
        assertThat(event.type()).isEqualTo(WorkOrderEventType.CREATED);
        assertThat(event.actor()).isSameAs(operator);
    }

    @Test
    void assignPublishesAssignedWithTheTechnician() {  // TC-FR-14-4 (event for the audit log, FR-32)
        FaultWorkOrder wo = fault(100L, WorkOrderStatus.OPEN, Priority.MEDIUM, null);

        service.assign(100L, new AssignRequest(tech1.getId(), null, 0L, false));

        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.ASSIGNED);
        WorkOrderEvent event = publishedEvents(1).get(0);
        assertThat(event.type()).isEqualTo(WorkOrderEventType.ASSIGNED);
        assertThat(event.newValue()).isSameAs(tech1);
        assertThat(event.oldValue()).isNull();
    }

    @Test
    void reassignPublishesPreviousAndNewTechnicianWithReason() {  // TC-FR-15-3 (both technicians notified)
        fault(101L, WorkOrderStatus.IN_PROGRESS, Priority.HIGH, tech1);

        service.assign(101L, new AssignRequest(tech2.getId(), " Teknisyen hastalandı ", 0L, false));

        WorkOrderEvent event = publishedEvents(1).get(0);
        assertThat(event.type()).isEqualTo(WorkOrderEventType.REASSIGNED);
        assertThat(event.oldValue()).isSameAs(tech1);
        assertThat(event.newValue()).isSameAs(tech2);
        assertThat(event.reason()).isEqualTo("Teknisyen hastalandı");
    }

    @Test
    void onlyActiveTechniciansCanBeAssigned() {  // TC-FR-14-5
        fault(102L, WorkOrderStatus.OPEN, Priority.LOW, null);
        assertThatThrownBy(() -> service.assign(102L, new AssignRequest(operator.getId(), null, 0L, false)))
                .isInstanceOf(ValidationException.class)
                .extracting("rule").isEqualTo("NotTechnician");
    }

    @Test
    void staleVersionIsRefused() {  // TC-NFR-12-1
        FaultWorkOrder wo = fault(103L, WorkOrderStatus.OPEN, Priority.LOW, null);
        assertThatThrownBy(() -> service.assign(103L, new AssignRequest(tech1.getId(), null, 5L, false)))
                .isInstanceOf(ConcurrentModificationException.class);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.OPEN);
    }

    @Test
    void urgentAssignmentToTechnicianWithRunningPmNeedsConfirmation() {  // TC-FR-26-2
        FaultWorkOrder urgent = fault(104L, WorkOrderStatus.OPEN, Priority.URGENT, null);
        PlannedWorkOrder pm = new PlannedWorkOrder(equipment(12L, Criticality.NORMAL), java.time.LocalDate.now());
        ReflectionTestUtils.setField(pm, "id", 200L);
        pm.setStatus(WorkOrderStatus.IN_PROGRESS);
        pm.setAssignedTechnician(tech1);
        when(workOrders.findPlannedInProgressOf(tech1.getId())).thenReturn(List.of(pm));

        assertThatThrownBy(() -> service.assign(104L, new AssignRequest(tech1.getId(), null, 0L, false)))
                .isInstanceOf(PmConflictException.class)
                .extracting("details").isInstanceOf(PmConflictDetails.class);
        assertThat(urgent.getStatus()).isEqualTo(WorkOrderStatus.OPEN);
        assertThat(pm.getStatus()).isEqualTo(WorkOrderStatus.IN_PROGRESS);
        verify(events, never()).publishEvent(any());
    }

    @Test
    void confirmedUrgentAssignmentPutsPmOnHoldAndLinksIt() {  // TC-FR-26-3
        FaultWorkOrder urgent = fault(105L, WorkOrderStatus.OPEN, Priority.URGENT, null);
        PlannedWorkOrder pm = new PlannedWorkOrder(equipment(12L, Criticality.NORMAL), java.time.LocalDate.now());
        pm.setStatus(WorkOrderStatus.IN_PROGRESS);
        pm.setAssignedTechnician(tech1);
        pm.setFindings("Rulman kontrol edildi");
        when(workOrders.findPlannedInProgressOf(tech1.getId())).thenReturn(List.of(pm));

        service.assign(105L, new AssignRequest(tech1.getId(), null, 0L, true));

        assertThat(urgent.getStatus()).isEqualTo(WorkOrderStatus.ASSIGNED);
        assertThat(pm.getStatus()).isEqualTo(WorkOrderStatus.ON_HOLD);
        assertThat(pm.getInterruptedBy()).isSameAs(urgent);
        assertThat(pm.getFindings()).isEqualTo("Rulman kontrol edildi");  // notes are kept
        List<WorkOrderEvent> sent = publishedEvents(2);
        assertThat(sent.get(1).workOrder()).isSameAs(pm);
        assertThat(sent.get(1).newValue()).isEqualTo(WorkOrderStatus.ON_HOLD);
        assertThat(sent.get(1).reason()).isEqualTo("Interrupted by urgent work order #105");
    }

    @Test
    void nonUrgentAssignmentDoesNotLookAtPlannedWork() {
        fault(106L, WorkOrderStatus.OPEN, Priority.HIGH, null);
        service.assign(106L, new AssignRequest(tech1.getId(), null, 0L, false));
        verify(workOrders, never()).findPlannedInProgressOf(any());
    }

    @Test
    void priorityChangeRecalculatesTargetDateFromCreation() {  // TC-FR-13-2, TC-FR-12-6
        FaultWorkOrder wo = fault(107L, WorkOrderStatus.OPEN, Priority.URGENT, null);
        wo.setOverdueNotified(true);

        service.changePriority(107L, new PriorityChangeRequest(Priority.LOW, null, 0L));

        assertThat(wo.getPriority()).isEqualTo(Priority.LOW);
        assertThat(wo.getTargetDate()).isEqualTo(wo.getCreatedAt().plusDays(14));
        assertThat(wo.isOverdueNotified()).isFalse();
        WorkOrderEvent event = publishedEvents(1).get(0);
        assertThat(event.type()).isEqualTo(WorkOrderEventType.PRIORITY_CHANGED);
        assertThat(event.oldValue()).isEqualTo(Priority.URGENT);
    }

    @Test
    void priorityChangeOfAssignedWorkOrderNeedsReason() {  // TC-FR-15-4
        fault(108L, WorkOrderStatus.ASSIGNED, Priority.MEDIUM, tech1);
        assertThatThrownBy(() -> service.changePriority(108L, new PriorityChangeRequest(Priority.HIGH, " ", 0L)))
                .isInstanceOf(ValidationException.class)
                .extracting("field").isEqualTo("reason");
    }

    @Test
    void priorityOfClosedWorkOrderCannotChange() {
        fault(109L, WorkOrderStatus.CLOSED, Priority.MEDIUM, tech1);
        assertThatThrownBy(() -> service.changePriority(109L, new PriorityChangeRequest(Priority.HIGH, "x", 0L)))
                .isInstanceOf(InvalidTransitionException.class);
    }

    @Test
    void rejectPublishesStatusChangeWithReason() {  // TC-FR-16-4
        FaultWorkOrder wo = fault(110L, WorkOrderStatus.OPEN, Priority.LOW, null);

        service.reject(110L, new RejectRequest("Mükerrer: #12 ile aynı", 0L));

        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.REJECTED);
        WorkOrderEvent event = publishedEvents(1).get(0);
        assertThat(event.type()).isEqualTo(WorkOrderEventType.STATUS_CHANGED);
        assertThat(event.oldValue()).isEqualTo(WorkOrderStatus.OPEN);
        assertThat(event.newValue()).isEqualTo(WorkOrderStatus.REJECTED);
        assertThat(event.reason()).isEqualTo("Mükerrer: #12 ile aynı");
    }

    @Test
    void operatorCommentsOnlyOnOwnOpenReports() {  // TC-FR-10-3, TC-FR-10-4
        FaultWorkOrder own = fault(111L, WorkOrderStatus.ASSIGNED, Priority.LOW, tech1);
        User otherOperator = user(5L, Role.OPERATOR);

        actAs(otherOperator);
        assertThatThrownBy(() -> service.addComment(111L, "Merhaba")).isInstanceOf(ForbiddenException.class);

        actAs(tech1);
        assertThatThrownBy(() -> service.addComment(111L, "Merhaba")).isInstanceOf(ForbiddenException.class);

        actAs(operator);
        var comment = service.addComment(111L, "  Hâlâ sızdırıyor  ");
        assertThat(comment.text()).isEqualTo("Hâlâ sızdırıyor");
        assertThat(own.getComments()).hasSize(1);

        own.setStatus(WorkOrderStatus.CLOSED);
        assertThatThrownBy(() -> service.addComment(111L, "Tekrar")).isInstanceOf(InvalidTransitionException.class);
    }
}
