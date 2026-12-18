package com.maintainflow.workorder;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access for fault and planned work orders.
 * The work order modules add their list and dashboard queries here.
 */
public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long>, JpaSpecificationExecutor<WorkOrder> {

    /** Open workload of a technician, shown on the assignment screen (FR-14). */
    long countByAssignedTechnicianIdAndStatusIn(Long technicianId, Collection<WorkOrderStatus> statuses);

    /** Number of work orders in the given statuses (used by the demo data of module 4). */
    long countByStatusIn(Collection<WorkOrderStatus> statuses);

    /** Newest work orders of an equipment, for "last 4 work orders on the same equipment" (FR-19). */
    List<WorkOrder> findTop5ByEquipmentIdOrderByCreatedAtDescIdDesc(Long equipmentId);

    /** Planned work orders that a technician has in progress (FR-26). */
    @Query("""
            select p from PlannedWorkOrder p where p.assignedTechnician.id = :technicianId
            and p.status = com.maintainflow.workorder.WorkOrderStatus.IN_PROGRESS
            """)
    List<PlannedWorkOrder> findPlannedInProgressOf(@Param("technicianId") Long technicianId);
}
