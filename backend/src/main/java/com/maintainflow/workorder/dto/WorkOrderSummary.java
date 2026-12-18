package com.maintainflow.workorder.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.user.User;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.WorkOrderType;

/**
 * One row in the work order lists: review queue, my reports, open faults on a machine
 * (FR-9, FR-10, FR-11). Fault-only fields are {@code null} for planned work orders.
 * {@code version} is sent back by the client when it changes the work order (NFR-12).
 */
public record WorkOrderSummary(Long id, WorkOrderType type, String title, WorkOrderStatus status,
                               Priority priority, LocalDateTime createdAt, LocalDateTime targetDate,
                               boolean overdue, Long equipmentId, String equipmentCode, String equipmentName,
                               String equipmentLocation, Criticality equipmentCriticality,
                               ProductionImpact impact, boolean safetyRisk, Long reporterId, String reporterName,
                               Long technicianId, String technicianName, LocalDate plannedDate,
                               int reopenCount, long version) {

    public static WorkOrderSummary from(WorkOrder w, LocalDateTime now) {
        Equipment e = w.getEquipment();
        String title = null;
        ProductionImpact impact = null;
        boolean safetyRisk = false;
        User reporter = null;
        LocalDate plannedDate = null;
        if (w instanceof FaultWorkOrder fault) {
            title = fault.getTitle();
            impact = fault.getImpact();
            safetyRisk = fault.isSafetyRisk();
            reporter = fault.getReporter();
        } else if (w instanceof PlannedWorkOrder planned) {
            plannedDate = planned.getPlannedDate();
        }
        User technician = w.getAssignedTechnician();
        return new WorkOrderSummary(w.getId(), w.getType(), title, w.getStatus(), w.getPriority(),
                w.getCreatedAt(), w.getTargetDate(), w.isOverdue(now), e.getId(), e.getCode(), e.getName(),
                e.getLocation(), e.getCriticality(), impact, safetyRisk,
                reporter == null ? null : reporter.getId(), reporter == null ? null : reporter.getFullName(),
                technician == null ? null : technician.getId(),
                technician == null ? null : technician.getFullName(),
                plannedDate, w.getReopenCount(), w.getVersion());
    }
}
