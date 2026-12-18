package com.maintainflow.equipment;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.maintainflow.workorder.WorkOrder;

/**
 * Read-only work order queries that the equipment module needs: the history of one machine
 * (FR-5), its active work orders for the status rule (FR-28) and fault counts for
 * repeated-failure detection (FR-31).
 * <p>
 * They are kept here instead of in {@code WorkOrderRepository} so that the work order
 * modules can change that repository without conflicts.
 */
public interface EquipmentWorkOrderRepository extends Repository<WorkOrder, Long> {

    /** All work orders of the equipment, newest first (FR-5). */
    @Query("select w from WorkOrder w where w.equipment.id = :equipmentId order by w.createdAt desc, w.id desc")
    List<WorkOrder> findHistory(@Param("equipmentId") Long equipmentId);

    /** Work orders of the equipment that are not Closed or Rejected (FR-28). */
    @Query("""
            select w from WorkOrder w where w.equipment.id = :equipmentId
            and w.status not in (com.maintainflow.workorder.WorkOrderStatus.CLOSED,
                                 com.maintainflow.workorder.WorkOrderStatus.REJECTED)
            """)
    List<WorkOrder> findActive(@Param("equipmentId") Long equipmentId);

    /**
     * Fault work orders per equipment created since the given time. Rejected reports are not
     * counted because they are wrong or duplicate reports (SDD Section 6.4).
     * Each row is {@code [equipmentId (Long), count (Long)]}.
     */
    @Query("""
            select f.equipment.id, count(f) from FaultWorkOrder f
            where f.createdAt >= :since and f.status <> com.maintainflow.workorder.WorkOrderStatus.REJECTED
            group by f.equipment.id
            """)
    List<Object[]> countFaultsPerEquipmentSince(@Param("since") LocalDateTime since);

    /** Same count for one equipment. */
    @Query("""
            select count(f) from FaultWorkOrder f
            where f.equipment.id = :equipmentId and f.createdAt >= :since
            and f.status <> com.maintainflow.workorder.WorkOrderStatus.REJECTED
            """)
    long countFaultsSince(@Param("equipmentId") Long equipmentId, @Param("since") LocalDateTime since);
}
