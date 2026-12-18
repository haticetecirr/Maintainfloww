package com.maintainflow.workorder.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.maintainflow.workorder.PartUsage;
import com.maintainflow.workorder.WorkOrder;

/** The work record shown on the work order page (FR-20): findings, actions, parts and completion. */
public record WorkRecordResponse(String findings, String actionsTaken, String completionNote, boolean noPartsUsed,
                                 List<Part> parts, LocalDateTime completedAt, LocalDateTime closedAt) {

    public record Part(Long id, String name, String code, BigDecimal quantity, String unit) {

        static Part from(PartUsage p) {
            return new Part(p.getId(), p.getName(), p.getCode(), p.getQuantity(), p.getUnit());
        }
    }

    public static WorkRecordResponse from(WorkOrder wo) {
        return new WorkRecordResponse(wo.getFindings(), wo.getActionsTaken(), wo.getCompletionNote(),
                wo.isNoPartsUsed(), wo.getParts().stream().map(Part::from).toList(), wo.getCompletedAt(),
                wo.getClosedAt());
    }
}
