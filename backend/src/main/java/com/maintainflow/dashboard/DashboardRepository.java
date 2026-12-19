package com.maintainflow.dashboard;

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
 * Read-only count and list queries of the dashboard (FR-30, SDD Section 6.4). Kept in the dashboard
 * package so that the work order and equipment modules can change their repositories freely.
 */
public interface DashboardRepository extends Repository<WorkOrder, Long> {

    long countByStatusIn(Collection<WorkOrderStatus> statuses);

    @Query("select count(w) from WorkOrder w where w.status in :pending and w.targetDate < :now")
    long countOverdue(@Param("pending") Collection<WorkOrderStatus> pending, @Param("now") LocalDateTime now);

    @Query("""
            select e from Equipment e
            where e.active = true and e.status = com.maintainflow.equipment.EquipmentStatus.OUT_OF_ORDER
            order by e.code
            """)
    List<Equipment> findOutOfOrderEquipment();

    /** Planned work orders still to do whose planned date is between the two dates. */
    @Query("""
            select p from PlannedWorkOrder p
            where p.status in :pending and p.plannedDate between :from and :to
            order by p.plannedDate, p.id
            """)
    List<PlannedWorkOrder> findPlannedDueBetween(@Param("pending") Collection<WorkOrderStatus> pending,
                                                 @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select p from PlannedWorkOrder p
            where p.status in :pending and p.targetDate < :now
            order by p.plannedDate, p.id
            """)
    List<PlannedWorkOrder> findOverduePlanned(@Param("pending") Collection<WorkOrderStatus> pending,
                                              @Param("now") LocalDateTime now);

    /** Work orders that were reopened at least once and are not Closed or Rejected again (FR-18). */
    @Query("""
            select w from WorkOrder w
            where w.reopenCount > 0 and w.status not in (com.maintainflow.workorder.WorkOrderStatus.CLOSED,
                                                         com.maintainflow.workorder.WorkOrderStatus.REJECTED)
            order by w.createdAt desc
            """)
    List<WorkOrder> findActiveReopened();

    List<WorkOrder> findByStatusOrderByCreatedAtAsc(WorkOrderStatus status);

    /**
     * Open work orders per active technician, including technicians with none.
     * Each row is {@code [id (Long), fullName (String), specialty (Specialty), count (Long)]}.
     */
    @Query("""
            select u.id, u.fullName, u.specialty, count(w.id) from User u
            left join WorkOrder w on w.assignedTechnician = u and w.status in :statuses
            where u.role = com.maintainflow.user.Role.TECHNICIAN and u.active = true
            group by u.id, u.fullName, u.specialty
            order by u.fullName
            """)
    List<Object[]> countOpenPerTechnician(@Param("statuses") Collection<WorkOrderStatus> statuses);
}
