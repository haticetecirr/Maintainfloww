package com.maintainflow.maintenance;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.common.exception.ConcurrentModificationException;
import com.maintainflow.common.exception.InvalidTransitionException;
import com.maintainflow.common.exception.NotFoundException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.maintenance.dto.PlannedDateRequest;
import com.maintainflow.maintenance.dto.PostponedMaintenanceItem;
import com.maintainflow.security.CurrentUser;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.dto.WorkOrderSummary;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;
import com.maintainflow.workorder.factory.WorkOrderFactory;

/**
 * Module 5: planned maintenance (UC-11, UC-12, FR-22 to FR-25, FR-27).
 * <ul>
 *   <li>creates the planned work orders 7 days before each equipment's next maintenance date (FR-23),</li>
 *   <li>sends the "target date passed" event once per work order (FR-24),</li>
 *   <li>updates the equipment's maintenance dates when a planned work order is completed (FR-25),</li>
 *   <li>lists postponed maintenance and lets the supervisor set a new date (FR-27).</li>
 * </ul>
 * Work orders are built by {@link WorkOrderFactory} (Factory) and every change publishes a
 * {@link WorkOrderEvent} (Observer), so the audit log, notifications and equipment status follow.
 * Dates are passed in as parameters, so the rules are tested without waiting for a real day.
 */
@Service
@Transactional
public class PlannedMaintenanceService {

    /** FR-23: planned work orders are created this many days before the maintenance date. */
    public static final int DAYS_AHEAD = 7;

    static final List<WorkOrderStatus> PENDING = List.of(WorkOrderStatus.OPEN, WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.ON_HOLD);

    private final PlannedMaintenanceRepository maintenanceRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderFactory factory;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher events;

    public PlannedMaintenanceService(PlannedMaintenanceRepository maintenanceRepository,
                                     WorkOrderRepository workOrderRepository, WorkOrderFactory factory,
                                     CurrentUser currentUser, ApplicationEventPublisher events) {
        this.maintenanceRepository = maintenanceRepository;
        this.workOrderRepository = workOrderRepository;
        this.factory = factory;
        this.currentUser = currentUser;
        this.events = events;
    }

    /**
     * FR-23: for every active equipment whose next maintenance date is at most 7 days away and that
     * has no active planned work order, creates one (status Open, planned date = next maintenance
     * date) and publishes CREATED. The actor is {@code null}: the system created it. The
     * notification listener reminds the supervisors, who assign it.
     *
     * @return the number of planned work orders created
     */
    public int createDuePlannedWorkOrders(LocalDate today) {
        List<Equipment> due = maintenanceRepository.findEquipmentDueWithoutPlannedWorkOrder(today.plusDays(DAYS_AHEAD));
        for (Equipment equipment : due) {
            PlannedWorkOrder pm = factory.createPlannedWorkOrder(equipment, equipment.getNextMaintenanceDate());
            workOrderRepository.save(pm);
            events.publishEvent(new WorkOrderEvent(WorkOrderEventType.CREATED, pm, null, null, pm.getStatus(), null));
        }
        return due.size();
    }

    /**
     * FR-24: publishes TARGET_DATE_PASSED once for each pending work order (fault or planned) whose
     * target date has passed; the flag makes sure it is sent only once. "Overdue" itself is not a
     * status: lists and the dashboard calculate it with {@code WorkOrder.isOverdue(now)}.
     *
     * @return the number of work orders that became overdue
     */
    public int notifyOverdue(LocalDateTime now) {
        List<WorkOrder> overdue = maintenanceRepository.findOverdueNotNotified(PENDING, now);
        for (WorkOrder wo : overdue) {
            wo.setOverdueNotified(true);
            events.publishEvent(new WorkOrderEvent(WorkOrderEventType.TARGET_DATE_PASSED, wo, null,
                    null, wo.getTargetDate(), null));
        }
        return overdue.size();
    }

    /**
     * FR-22, FR-25: a planned work order was completed, so the equipment's last maintenance date
     * becomes the completion date and the next one is that date plus the interval.
     */
    public void recordCompletion(PlannedWorkOrder pm) {
        LocalDate done = pm.getCompletedAt() != null ? pm.getCompletedAt().toLocalDate() : LocalDate.now();
        Equipment equipment = pm.getEquipment();
        equipment.setLastMaintenanceDate(done);
        equipment.setNextMaintenanceDate(done.plusDays(equipment.getMaintenanceIntervalDays()));
    }

    /** FR-27: planned work orders that are On Hold or past their planned date and not completed. */
    @Transactional(readOnly = true)
    public List<PostponedMaintenanceItem> postponed(LocalDate today) {
        LocalDateTime now = LocalDateTime.now();
        return maintenanceRepository.findPostponed(PENDING, today).stream()
                .map(pm -> PostponedMaintenanceItem.from(pm, today, now))
                .toList();
    }

    /**
     * FR-27: the supervisor sets a new planned date (today or later). The original date is kept,
     * the target date moves with it and the overdue flag is reset, so a new "target date passed"
     * notification can be sent if the new date is missed too. Publishes PLANNED_DATE_CHANGED,
     * which the audit log records.
     */
    public WorkOrderSummary changePlannedDate(Long id, PlannedDateRequest request, LocalDate today) {
        WorkOrder wo = workOrderRepository.findById(id).orElseThrow(() -> new NotFoundException("Work order", id));
        if (request.version() == null || request.version() != wo.getVersion()) {
            throw new ConcurrentModificationException();
        }
        if (!(wo instanceof PlannedWorkOrder pm)) {
            throw new ValidationException("plannedDate", "NotPlanned",
                    "Only planned maintenance work orders have a planned date");
        }
        if (!pm.getStatus().isPending()) {
            throw new InvalidTransitionException("The planned date can be changed only before the work is completed");
        }
        LocalDate newDate = request.plannedDate();
        if (newDate.isBefore(today)) {
            throw new ValidationException("plannedDate", "PastDate", "The new planned date cannot be in the past");
        }
        if (newDate.equals(pm.getPlannedDate())) {
            throw new ValidationException("plannedDate", "SameDate", "The work order already has this planned date");
        }
        LocalDate old = pm.getPlannedDate();
        pm.setPlannedDate(newDate);
        pm.setTargetDate(newDate.atTime(23, 59));
        pm.setOverdueNotified(false);
        String reason = request.reason() == null || request.reason().isBlank() ? null : request.reason().trim();
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.PLANNED_DATE_CHANGED, pm, currentUser.get(),
                old, newDate, reason));
        workOrderRepository.flush();
        return WorkOrderSummary.from(pm, LocalDateTime.now());
    }
}
