package com.maintainflow.equipment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.WorkOrderType;

/**
 * One work order in the history of an equipment (FR-5): faults, planned maintenance,
 * findings and parts used. Fields that belong to the other work order type are {@code null}.
 */
public record WorkOrderHistoryItem(Long id, WorkOrderType type, String title, ProductionImpact impact,
                                   WorkOrderStatus status, Priority priority, LocalDateTime createdAt,
                                   LocalDate plannedDate, LocalDateTime completedAt, LocalDateTime closedAt,
                                   String reporterName, String technicianName, String findings,
                                   String actionsTaken, boolean noPartsUsed, List<Part> parts) {

    public record Part(String name, String code, BigDecimal quantity, String unit) {
    }

    public static WorkOrderHistoryItem from(WorkOrder w) {
        String title = null;
        ProductionImpact impact = null;
        String reporterName = null;
        LocalDate plannedDate = null;
        if (w instanceof FaultWorkOrder fault) {
            title = fault.getTitle();
            impact = fault.getImpact();
            reporterName = fault.getReporter() == null ? null : fault.getReporter().getFullName();
        } else if (w instanceof PlannedWorkOrder planned) {
            plannedDate = planned.getPlannedDate();
        }
        String technicianName = w.getAssignedTechnician() == null ? null : w.getAssignedTechnician().getFullName();
        List<Part> parts = w.getParts().stream()
                .map(p -> new Part(p.getName(), p.getCode(), p.getQuantity(), p.getUnit()))
                .toList();
        return new WorkOrderHistoryItem(w.getId(), w.getType(), title, impact, w.getStatus(), w.getPriority(),
                w.getCreatedAt(), plannedDate, w.getCompletedAt(), w.getClosedAt(), reporterName, technicianName,
                w.getFindings(), w.getActionsTaken(), w.isNoPartsUsed(), parts);
    }
}
