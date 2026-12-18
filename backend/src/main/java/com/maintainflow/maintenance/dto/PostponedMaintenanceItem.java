package com.maintainflow.maintenance.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.dto.WorkOrderSummary;

/**
 * One row of the "Postponed maintenance" list (FR-27): the planned work order, its original and
 * current planned date, how many days it is behind the original date and, if an urgent fault
 * interrupted it, which one (FR-26).
 */
public record PostponedMaintenanceItem(WorkOrderSummary workOrder, LocalDate originalPlannedDate,
                                       LocalDate plannedDate, long daysLate, Long interruptedById,
                                       String interruptedByTitle) {

    public static PostponedMaintenanceItem from(PlannedWorkOrder pm, LocalDate today, LocalDateTime now) {
        FaultWorkOrder urgent = pm.getInterruptedBy();
        long daysLate = Math.max(0, ChronoUnit.DAYS.between(pm.getOriginalPlannedDate(), today));
        return new PostponedMaintenanceItem(WorkOrderSummary.from(pm, now), pm.getOriginalPlannedDate(),
                pm.getPlannedDate(), daysLate, urgent == null ? null : urgent.getId(),
                urgent == null ? null : urgent.getTitle());
    }
}
