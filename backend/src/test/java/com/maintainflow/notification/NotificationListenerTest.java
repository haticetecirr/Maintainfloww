package com.maintainflow.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.user.Role;
import com.maintainflow.user.Specialty;
import com.maintainflow.user.User;
import com.maintainflow.user.UserRepository;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;

/**
 * FR-29: every row of the notification table, plus the rules that nobody is notified about their
 * own action, inactive users get nothing and technicians hear only about their own work orders.
 */
class NotificationListenerTest {

    private NotificationRepository notifications;
    private NotificationListener listener;

    private final User supervisor1 = user(1L, Role.SUPERVISOR);
    private final User supervisor2 = user(2L, Role.SUPERVISOR);
    private final User operator = user(3L, Role.OPERATOR);
    private final User tech1 = user(4L, Role.TECHNICIAN);
    private final User tech2 = user(5L, Role.TECHNICIAN);
    private final Equipment equipment = equipment();

    @BeforeEach
    void setUp() {
        notifications = mock(NotificationRepository.class);
        UserRepository users = mock(UserRepository.class);
        when(users.findByRoleAndActiveTrueOrderByFullNameAsc(Role.SUPERVISOR)).thenReturn(List.of(supervisor1, supervisor2));
        listener = new NotificationListener(notifications, users);
    }

    private static User user(Long id, Role role) {
        User u = new User("u" + id, "hash", "User " + id, role, role == Role.TECHNICIAN ? Specialty.MECHANICAL : null);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private static Equipment equipment() {
        Equipment e = new Equipment("PRS-01", "Hidrolik Pres 1", EquipmentCategory.PRESS, "Pres Holü",
                Criticality.CRITICAL, 45);
        ReflectionTestUtils.setField(e, "id", 10L);
        return e;
    }

    private FaultWorkOrder fault(Priority priority) {
        FaultWorkOrder wo = new FaultWorkOrder(equipment, operator, "Koç inmiyor", "Basınç düşük",
                ProductionImpact.STOPPED, false);
        ReflectionTestUtils.setField(wo, "id", 20L);
        wo.setPriority(priority);
        wo.setAssignedTechnician(tech1);
        return wo;
    }

    private PlannedWorkOrder planned() {
        PlannedWorkOrder pm = new PlannedWorkOrder(equipment, LocalDate.of(2026, 12, 25));
        ReflectionTestUtils.setField(pm, "id", 21L);
        pm.setPriority(Priority.MEDIUM);
        return pm;
    }

    private List<Notification> saved() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notifications, Mockito.atLeast(0)).save(captor.capture());
        return captor.getAllValues();
    }

    private void fire(WorkOrderEventType type, WorkOrder wo, User actor, Object oldValue, Object newValue) {
        listener.on(new WorkOrderEvent(type, wo, actor, oldValue, newValue, null));
    }

    @Test
    void newFaultNotifiesSupervisorsAndUrgentIsHighlighted() {
        FaultWorkOrder wo = fault(Priority.URGENT);
        wo.setAssignedTechnician(null);
        fire(WorkOrderEventType.CREATED, wo, operator, null, WorkOrderStatus.OPEN);
        assertThat(saved()).extracting(n -> n.getRecipient().getId(), Notification::getType, Notification::isUrgent)
                .containsExactly(tuple(1L, NotificationType.NEW_FAULT, true), tuple(2L, NotificationType.NEW_FAULT, true));
        assertThat(saved().get(0).getMessage()).contains("#20", "PRS-01");
    }

    @Test
    void nonUrgentFaultIsNotHighlighted() {
        fire(WorkOrderEventType.CREATED, fault(Priority.MEDIUM), operator, null, WorkOrderStatus.OPEN);
        assertThat(saved()).extracting(Notification::isUrgent).containsOnly(false);
    }

    @Test
    void plannedWorkOrderFromTheDailyJobNotifiesSupervisors() {
        fire(WorkOrderEventType.CREATED, planned(), null, null, WorkOrderStatus.OPEN);
        assertThat(saved()).extracting(n -> n.getRecipient().getId(), Notification::getType)
                .containsExactly(tuple(1L, NotificationType.PM_CREATED), tuple(2L, NotificationType.PM_CREATED));
    }

    @Test
    void assignmentNotifiesOnlyThatTechnician() {
        fire(WorkOrderEventType.ASSIGNED, fault(Priority.HIGH), supervisor1, null, tech1);
        assertThat(saved()).extracting(n -> n.getRecipient().getId(), Notification::getType)
                .containsExactly(tuple(4L, NotificationType.ASSIGNED));
    }

    @Test
    void reassignmentNotifiesPreviousAndNewTechnician() {
        FaultWorkOrder wo = fault(Priority.HIGH);
        wo.setAssignedTechnician(tech2);
        fire(WorkOrderEventType.REASSIGNED, wo, supervisor1, tech1, tech2);
        assertThat(saved()).extracting(n -> n.getRecipient().getId(), Notification::getType)
                .containsExactly(tuple(4L, NotificationType.UNASSIGNED), tuple(5L, NotificationType.ASSIGNED));
    }

    @Test
    void priorityChangeNotifiesTheAssignedTechnician() {
        fire(WorkOrderEventType.PRIORITY_CHANGED, fault(Priority.URGENT), supervisor1, Priority.HIGH, Priority.URGENT);
        assertThat(saved()).extracting(n -> n.getRecipient().getId(), Notification::getType)
                .containsExactly(tuple(4L, NotificationType.PRIORITY_CHANGED));
    }

    @Test
    void priorityChangeOfUnassignedReportNotifiesNobody() {
        FaultWorkOrder wo = fault(Priority.URGENT);
        wo.setAssignedTechnician(null);
        fire(WorkOrderEventType.PRIORITY_CHANGED, wo, supervisor1, Priority.HIGH, Priority.URGENT);
        verify(notifications, never()).save(any());
    }

    @Test
    void completedNotifiesSupervisors() {
        fire(WorkOrderEventType.STATUS_CHANGED, fault(Priority.HIGH), tech1, WorkOrderStatus.IN_PROGRESS,
                WorkOrderStatus.COMPLETED);
        assertThat(saved()).extracting(n -> n.getRecipient().getId(), Notification::getType)
                .containsExactly(tuple(1L, NotificationType.COMPLETED), tuple(2L, NotificationType.COMPLETED));
    }

    @Test
    void closedAndRejectedNotifyTheReportingOperator() {
        fire(WorkOrderEventType.STATUS_CHANGED, fault(Priority.HIGH), supervisor1, WorkOrderStatus.COMPLETED,
                WorkOrderStatus.CLOSED);
        fire(WorkOrderEventType.STATUS_CHANGED, fault(Priority.LOW), supervisor1, WorkOrderStatus.OPEN,
                WorkOrderStatus.REJECTED);
        assertThat(saved()).extracting(n -> n.getRecipient().getId(), Notification::getType)
                .containsExactly(tuple(3L, NotificationType.CLOSED), tuple(3L, NotificationType.REJECTED));
    }

    @Test
    void closingPlannedWorkOrderNotifiesNobody() {
        fire(WorkOrderEventType.STATUS_CHANGED, planned(), supervisor1, WorkOrderStatus.COMPLETED,
                WorkOrderStatus.CLOSED);
        verify(notifications, never()).save(any());
    }

    @Test
    void reopenNotifiesTheAssignedTechnician() {
        fire(WorkOrderEventType.REOPENED, fault(Priority.HIGH), supervisor1, WorkOrderStatus.CLOSED,
                WorkOrderStatus.ASSIGNED);
        assertThat(saved()).extracting(n -> n.getRecipient().getId(), Notification::getType)
                .containsExactly(tuple(4L, NotificationType.REOPENED));
    }

    @Test
    void targetDatePassedNotifiesTechnicianAndSupervisors() {
        fire(WorkOrderEventType.TARGET_DATE_PASSED, fault(Priority.HIGH), null, null, null);
        assertThat(saved()).extracting(n -> n.getRecipient().getId(), Notification::getType).containsExactly(
                tuple(4L, NotificationType.TARGET_DATE_PASSED), tuple(1L, NotificationType.TARGET_DATE_PASSED),
                tuple(2L, NotificationType.TARGET_DATE_PASSED));
    }

    @Test
    void otherStatusChangesAndDateChangesNotifyNobody() {
        fire(WorkOrderEventType.STATUS_CHANGED, fault(Priority.HIGH), tech1, WorkOrderStatus.ASSIGNED,
                WorkOrderStatus.IN_PROGRESS);
        fire(WorkOrderEventType.PLANNED_DATE_CHANGED, planned(), supervisor1, LocalDate.of(2026, 12, 25),
                LocalDate.of(2026, 12, 28));
        verify(notifications, never()).save(any());
    }

    @Test
    void nobodyIsNotifiedAboutTheirOwnAction() {
        // supervisor1 reports a fault: only supervisor2 is notified.
        fire(WorkOrderEventType.CREATED, fault(Priority.HIGH), supervisor1, null, WorkOrderStatus.OPEN);
        assertThat(saved()).extracting(n -> n.getRecipient().getId()).containsExactly(2L);
    }

    @Test
    void inactiveUsersAreNotNotified() {
        operator.deactivate();
        fire(WorkOrderEventType.STATUS_CHANGED, fault(Priority.HIGH), supervisor1, WorkOrderStatus.OPEN,
                WorkOrderStatus.REJECTED);
        verify(notifications, never()).save(any());
    }
}
