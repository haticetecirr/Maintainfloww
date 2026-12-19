package com.maintainflow.maintenance;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.maintainflow.equipment.Equipment;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderStatus;

/**
 * Read queries of the planned maintenance module (FR-23, FR-24, FR-27). Work orders are saved
 * through {@code WorkOrderRepository}; this interface only reads, so it never conflicts with the
 * work order modules.
 */
public interface PlannedMaintenanceRepository extends Repository<WorkOrder, Long> {

    /**
     * FR-23: active equipment whose next maintenance date is on or before {@code until} and that
     * has no planned work order which is still active (not Closed or Rejected).
     */
    @Query("""
            select e from Equipment e
            where e.active = true and e.nextMaintenanceDate is not null and e.nextMaintenanceDate <= :until
            and not exists (select p.id from PlannedWorkOrder p where p.equipment = e
                            and p.status not in (com.maintainflow.workorder.WorkOrderStatus.CLOSED,
                                                 com.maintainflow.workorder.WorkOrderStatus.REJECTED))
            order by e.nextMaintenanceDate, e.code
            """)
    List<Equipment> findEquipmentDueWithoutPlannedWorkOrder(@Param("until") LocalDate until);

    /** FR-24: pending work orders whose target date has passed and that were not notified yet. */
    @Query("""
            select w from WorkOrder w
            where w.status in :pending and w.targetDate < :now and w.overdueNotified = false
            order by w.targetDate
            """)
    List<WorkOrder> findOverdueNotNotified(@Param("pending") Collection<WorkOrderStatus> pending,
                                           @Param("now") LocalDateTime now);

    /**
     * FR-27: planned work orders that are On Hold or past their planned date and not yet completed,
     * oldest planned date first.
     */
    @Query("""
            select p from PlannedWorkOrder p
            where p.status in :pending
            and (p.status = com.maintainflow.workorder.WorkOrderStatus.ON_HOLD or p.plannedDate < :today)
            order by p.plannedDate, p.id
            """)
    List<PlannedWorkOrder> findPostponed(@Param("pending") Collection<WorkOrderStatus> pending,
                                         @Param("today") LocalDate today);
}
