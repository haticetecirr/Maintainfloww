package com.maintainflow.workorder;

import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for fault and planned work orders.
 * The work order modules add their list and dashboard queries here.
 */
public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long> {

    /** Open workload of a technician, shown on the assignment screen (FR-14). */
    long countByAssignedTechnicianIdAndStatusIn(Long technicianId, Collection<WorkOrderStatus> statuses);
}
