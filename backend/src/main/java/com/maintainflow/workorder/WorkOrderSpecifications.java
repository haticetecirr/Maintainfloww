package com.maintainflow.workorder;

import java.util.Collection;

import org.springframework.data.jpa.domain.Specification;

/**
 * Optional filters of the work order list (GET /api/work-orders). A {@code null} or empty value
 * means "no filter". All values are bound as parameters, never concatenated (NFR-4).
 */
public final class WorkOrderSpecifications {

    private WorkOrderSpecifications() {
    }

    public static Specification<WorkOrder> hasEquipment(Long equipmentId) {
        return (root, query, cb) -> equipmentId == null ? null : cb.equal(root.get("equipment").get("id"), equipmentId);
    }

    public static Specification<WorkOrder> hasType(WorkOrderType type) {
        return (root, query, cb) -> type == null ? null
                : cb.equal(root.type(), type == WorkOrderType.FAULT ? FaultWorkOrder.class : PlannedWorkOrder.class);
    }

    public static Specification<WorkOrder> hasStatusIn(Collection<WorkOrderStatus> statuses) {
        return (root, query, cb) -> statuses == null || statuses.isEmpty() ? null : root.get("status").in(statuses);
    }

    /** Not Closed or Rejected. */
    public static Specification<WorkOrder> isActive(Boolean active) {
        return (root, query, cb) -> {
            if (active == null) {
                return null;
            }
            var finalStatus = root.get("status").in(WorkOrderStatus.CLOSED, WorkOrderStatus.REJECTED);
            return active ? cb.not(finalStatus) : finalStatus;
        };
    }

    /** Fault reports written by the user (FR-10). */
    public static Specification<WorkOrder> reportedBy(Long userId) {
        return (root, query, cb) -> userId == null ? null
                : cb.equal(cb.treat(root, FaultWorkOrder.class).get("reporter").get("id"), userId);
    }

    /** Work orders assigned to the technician (FR-19). */
    public static Specification<WorkOrder> assignedTo(Long technicianId) {
        return (root, query, cb) -> technicianId == null ? null
                : cb.equal(root.get("assignedTechnician").get("id"), technicianId);
    }
}
