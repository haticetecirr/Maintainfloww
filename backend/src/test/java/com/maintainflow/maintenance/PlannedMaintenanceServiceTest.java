package com.maintainflow.maintenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import com.maintainflow.common.exception.ConcurrentModificationException;
import com.maintainflow.common.exception.InvalidTransitionException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.maintenance.dto.PlannedDateRequest;
import com.maintainflow.security.CurrentUser;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;
import com.maintainflow.workorder.factory.WorkOrderFactory;
import com.maintainflow.workorder.priority.ImpactBasedPriorityStrategy;

/**
 * Unit tests of the planned maintenance rules with Mockito (no database): the daily job (FR-23),
 * the overdue notification (FR-24), the maintenance dates after completion (FR-22, FR-25) and the
 * new planned date of postponed maintenance (FR-27, NFR-12).
 */
class PlannedMaintenanceServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 18);

    private PlannedMaintenanceRepository maintenanceRepository;
    private WorkOrderRepository workOrders;
    private ApplicationEventPublisher events;
    private PlannedMaintenanceService service;

    private final User supervisor = supervisor();

    @BeforeEach
    void setUp() {
        maintenanceRepository = mock(PlannedMaintenanceRepository.class);
        workOrders = mock(WorkOrderRepository.class);
        events = mock(ApplicationEventPublisher.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        when(currentUser.get()).thenReturn(supervisor);
        service = new PlannedMaintenanceService(maintenanceRepository, workOrders,
                new WorkOrderFactory(new ImpactBasedPriorityStrategy()), currentUser, events);
    }

    private static User supervisor() {
        User u = new User("supervisor1", "hash", "Serkan Uçar", Role.SUPERVISOR, null);
        ReflectionTestUtils.setField(u, "id", 1L);
        return u;
    }

    private static Equipment equipment(String code, int interval, LocalDate next) {
        Equipment e = new Equipment(code, "Kompresör", EquipmentCategory.COMPRESSOR, "Kompresör Odası",
                Criticality.NORMAL, interval);
        e.setNextMaintenanceDate(next);
        return e;
    }

    private PlannedWorkOrder planned(Long id, LocalDate date, WorkOrderStatus status) {
        PlannedWorkOrder pm = new WorkOrderFactory(new ImpactBasedPriorityStrategy())
                .createPlannedWorkOrder(equipment("KMP-01", 90, date), date);
        ReflectionTestUtils.setField(pm, "id", id);
        pm.setStatus(status);
        when(workOrders.findById(id)).thenReturn(Optional.of(pm));
        return pm;
    }

    private List<WorkOrderEvent> publishedEvents(int times) {
        ArgumentCaptor<WorkOrderEvent> captor = ArgumentCaptor.forClass(WorkOrderEvent.class);
        verify(events, org.mockito.Mockito.times(times)).publishEvent(captor.capture());
        return captor.getAllValues();
    }

    // ---------------------------------------------------------------- FR-23

    @Test
    void dailyJobLooksSevenDaysAhead() {
        when(maintenanceRepository.findEquipmentDueWithoutPlannedWorkOrder(any())).thenReturn(List.of());
        service.createDuePlannedWorkOrders(TODAY);
        verify(maintenanceRepository).findEquipmentDueWithoutPlannedWorkOrder(LocalDate.of(2026, 12, 25));
    }

    @Test
    void dailyJobCreatesOpenPlannedWorkOrderOnTheNextMaintenanceDate() {
        Equipment due = equipment("KMP-01", 90, TODAY.plusDays(7));
        when(maintenanceRepository.findEquipmentDueWithoutPlannedWorkOrder(any())).thenReturn(List.of(due));

        int created = service.createDuePlannedWorkOrders(TODAY);

        assertThat(created).isEqualTo(1);
        ArgumentCaptor<WorkOrder> saved = ArgumentCaptor.forClass(WorkOrder.class);
        verify(workOrders).save(saved.capture());
        PlannedWorkOrder pm = (PlannedWorkOrder) saved.getValue();
        assertThat(pm.getEquipment()).isSameAs(due);
        assertThat(pm.getStatus()).isEqualTo(WorkOrderStatus.OPEN);
        assertThat(pm.getPriority()).isEqualTo(Priority.MEDIUM);
        assertThat(pm.getPlannedDate()).isEqualTo(TODAY.plusDays(7));
        assertThat(pm.getOriginalPlannedDate()).isEqualTo(TODAY.plusDays(7));
        assertThat(pm.getTargetDate()).isEqualTo(TODAY.plusDays(7).atTime(23, 59));

        WorkOrderEvent event = publishedEvents(1).get(0);
        assertThat(event.type()).isEqualTo(WorkOrderEventType.CREATED);
        assertThat(event.workOrder()).isSameAs(pm);
        assertThat(event.actor()).as("created by the system").isNull();
    }

    @Test
    void dailyJobCreatesNothingWhenNoEquipmentIsDue() {
        when(maintenanceRepository.findEquipmentDueWithoutPlannedWorkOrder(any())).thenReturn(List.of());
        assertThat(service.createDuePlannedWorkOrders(TODAY)).isZero();
        verify(workOrders, never()).save(any());
        verify(events, never()).publishEvent(any());
    }

    // ---------------------------------------------------------------- FR-24

    @Test
    void overdueWorkOrdersAreNotifiedOnceAndFlagged() {
        PlannedWorkOrder pm = planned(5L, TODAY.minusDays(2), WorkOrderStatus.ASSIGNED);
        LocalDateTime now = TODAY.atTime(6, 0);
        when(maintenanceRepository.findOverdueNotNotified(anyCollection(), eq(now))).thenReturn(List.of(pm));

        assertThat(service.notifyOverdue(now)).isEqualTo(1);

        assertThat(pm.isOverdueNotified()).isTrue();
        WorkOrderEvent event = publishedEvents(1).get(0);
        assertThat(event.type()).isEqualTo(WorkOrderEventType.TARGET_DATE_PASSED);
        assertThat(event.workOrder()).isSameAs(pm);
        assertThat(event.actor()).isNull();
    }

    @Test
    void overdueJobAsksOnlyForPendingStatuses() {
        LocalDateTime now = TODAY.atTime(6, 0);
        service.notifyOverdue(now);
        verify(maintenanceRepository).findOverdueNotNotified(PlannedMaintenanceService.PENDING, now);
        assertThat(PlannedMaintenanceService.PENDING).containsExactly(WorkOrderStatus.OPEN,
                WorkOrderStatus.ASSIGNED, WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.ON_HOLD);
    }

    // ---------------------------------------------------------------- FR-22, FR-25

    @Test
    void completionUpdatesLastAndNextMaintenanceDate() {
        PlannedWorkOrder pm = planned(6L, TODAY.minusDays(1), WorkOrderStatus.COMPLETED);
        pm.setCompletedAt(TODAY.atTime(14, 30));
        pm.getEquipment().setLastMaintenanceDate(TODAY.minusDays(95));

        service.recordCompletion(pm);

        assertThat(pm.getEquipment().getLastMaintenanceDate()).isEqualTo(TODAY);
        assertThat(pm.getEquipment().getNextMaintenanceDate()).isEqualTo(TODAY.plusDays(90));
    }

    // ---------------------------------------------------------------- FR-27

    @Test
    void supervisorSetsNewPlannedDate() {
        PlannedWorkOrder pm = planned(7L, TODAY.minusDays(3), WorkOrderStatus.ON_HOLD);
        pm.setOverdueNotified(true);

        var result = service.changePlannedDate(7L, new PlannedDateRequest(TODAY.plusDays(2), "  Parça bekleniyor ", 0L),
                TODAY);

        assertThat(pm.getPlannedDate()).isEqualTo(TODAY.plusDays(2));
        assertThat(pm.getOriginalPlannedDate()).as("original date is kept").isEqualTo(TODAY.minusDays(3));
        assertThat(pm.getTargetDate()).isEqualTo(TODAY.plusDays(2).atTime(23, 59));
        assertThat(pm.isOverdueNotified()).isFalse();
        assertThat(pm.getStatus()).isEqualTo(WorkOrderStatus.ON_HOLD);
        assertThat(result.plannedDate()).isEqualTo(TODAY.plusDays(2));

        WorkOrderEvent event = publishedEvents(1).get(0);
        assertThat(event.type()).isEqualTo(WorkOrderEventType.PLANNED_DATE_CHANGED);
        assertThat(event.oldValue()).isEqualTo(TODAY.minusDays(3));
        assertThat(event.newValue()).isEqualTo(TODAY.plusDays(2));
        assertThat(event.reason()).isEqualTo("Parça bekleniyor");
        assertThat(event.actor()).isSameAs(supervisor);
    }

    @Test
    void todayIsAllowedAndReasonIsOptional() {
        PlannedWorkOrder pm = planned(8L, TODAY.minusDays(1), WorkOrderStatus.ASSIGNED);
        service.changePlannedDate(8L, new PlannedDateRequest(TODAY, " ", 0L), TODAY);
        assertThat(pm.getPlannedDate()).isEqualTo(TODAY);
        assertThat(publishedEvents(1).get(0).reason()).isNull();
    }

    @Test
    void newPlannedDateCannotBeInThePast() {
        PlannedWorkOrder pm = planned(9L, TODAY.minusDays(3), WorkOrderStatus.ON_HOLD);
        assertThatThrownBy(() -> service.changePlannedDate(9L,
                new PlannedDateRequest(TODAY.minusDays(1), null, 0L), TODAY))
                .isInstanceOf(ValidationException.class)
                .extracting("rule").isEqualTo("PastDate");
        assertThat(pm.getPlannedDate()).isEqualTo(TODAY.minusDays(3));
        verify(events, never()).publishEvent(any());
    }

    @Test
    void samePlannedDateIsRefused() {
        planned(10L, TODAY.plusDays(1), WorkOrderStatus.OPEN);
        assertThatThrownBy(() -> service.changePlannedDate(10L,
                new PlannedDateRequest(TODAY.plusDays(1), null, 0L), TODAY))
                .isInstanceOf(ValidationException.class)
                .extracting("rule").isEqualTo("SameDate");
    }

    @Test
    void completedOrClosedPlannedWorkOrderCannotBeMoved() {
        for (WorkOrderStatus status : List.of(WorkOrderStatus.COMPLETED, WorkOrderStatus.CLOSED)) {
            planned(11L, TODAY.minusDays(1), status);
            assertThatThrownBy(() -> service.changePlannedDate(11L,
                    new PlannedDateRequest(TODAY.plusDays(3), null, 0L), TODAY))
                    .isInstanceOf(InvalidTransitionException.class);
        }
        verify(events, never()).publishEvent(any());
    }

    @Test
    void faultWorkOrderHasNoPlannedDate() {
        FaultWorkOrder fault = new FaultWorkOrder(equipment("KMP-02", 90, null), supervisor, "Kaçak", "Hava kaçağı",
                ProductionImpact.NO_IMPACT, false);
        when(workOrders.findById(12L)).thenReturn(Optional.of(fault));
        assertThatThrownBy(() -> service.changePlannedDate(12L,
                new PlannedDateRequest(TODAY.plusDays(3), null, 0L), TODAY))
                .isInstanceOf(ValidationException.class)
                .extracting("rule").isEqualTo("NotPlanned");
    }

    @Test
    void staleVersionIsRefused() {
        planned(13L, TODAY.minusDays(1), WorkOrderStatus.ON_HOLD);
        assertThatThrownBy(() -> service.changePlannedDate(13L,
                new PlannedDateRequest(TODAY.plusDays(3), null, 5L), TODAY))
                .isInstanceOf(ConcurrentModificationException.class);
        verify(events, never()).publishEvent(any());
    }
}
