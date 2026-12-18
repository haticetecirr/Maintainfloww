package com.maintainflow.dashboard.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.maintainflow.equipment.dto.EquipmentResponse;
import com.maintainflow.workorder.dto.WorkOrderSummary;

/**
 * All figures of the shared dashboard (FR-30).
 *
 * @param openWorkOrders        work orders still to do: Open, Assigned, In Progress or On Hold
 * @param overdueWorkOrders     of those, the ones whose target date has passed (FR-24)
 * @param outOfOrderEquipment   active equipment that is Out of Order now (FR-28)
 * @param repeatedFailures      repeated-failure equipment (FR-31)
 * @param plannedDueNext7Days   planned work orders to do in the next 7 days
 * @param overduePlanned        planned work orders past their planned date (FR-24)
 * @param reopened              reopened work orders that are not closed again (FR-18)
 * @param onHold                work orders On Hold
 * @param technicianWorkload    open work orders per technician
 */
public record DashboardResponse(long openWorkOrders, long overdueWorkOrders,
                                List<EquipmentItem> outOfOrderEquipment,
                                List<EquipmentResponse> repeatedFailures,
                                List<WorkOrderSummary> plannedDueNext7Days,
                                List<WorkOrderSummary> overduePlanned,
                                List<WorkOrderSummary> reopened,
                                List<WorkOrderSummary> onHold,
                                List<TechnicianWorkload> technicianWorkload,
                                LocalDateTime generatedAt) {
}
