package com.maintainflow.dashboard;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.dashboard.dto.DashboardResponse;
import com.maintainflow.dashboard.dto.EquipmentItem;
import com.maintainflow.dashboard.dto.TechnicianWorkload;
import com.maintainflow.equipment.EquipmentService;
import com.maintainflow.user.Specialty;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.dto.WorkOrderSummary;

/**
 * Builds the shared dashboard (UC-14, FR-30, SDD Section 6.4) with count and list queries.
 * Repeated failures (FR-31) come from the equipment module.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    static final List<WorkOrderStatus> PENDING = List.of(WorkOrderStatus.OPEN, WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.ON_HOLD);

    /** Work a technician is responsible for (same statuses as the assignment screen, FR-14). */
    static final List<WorkOrderStatus> TECHNICIAN_OPEN = List.of(WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.ON_HOLD);

    /** "PMs due in the next 7 days" (FR-30). */
    public static final int DUE_DAYS = 7;

    private final DashboardRepository dashboardRepository;
    private final EquipmentService equipmentService;

    public DashboardService(DashboardRepository dashboardRepository, EquipmentService equipmentService) {
        this.dashboardRepository = dashboardRepository;
        this.equipmentService = equipmentService;
    }

    public DashboardResponse build(LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        List<TechnicianWorkload> workload = dashboardRepository.countOpenPerTechnician(TECHNICIAN_OPEN).stream()
                .map(r -> new TechnicianWorkload((Long) r[0], (String) r[1], (Specialty) r[2], (Long) r[3]))
                .toList();
        return new DashboardResponse(
                dashboardRepository.countByStatusIn(PENDING),
                dashboardRepository.countOverdue(PENDING, now),
                dashboardRepository.findOutOfOrderEquipment().stream().map(EquipmentItem::from).toList(),
                equipmentService.findRepeatedFailures(),
                summaries(dashboardRepository.findPlannedDueBetween(PENDING, today, today.plusDays(DUE_DAYS)), now),
                summaries(dashboardRepository.findOverduePlanned(PENDING, now), now),
                summaries(dashboardRepository.findActiveReopened(), now),
                summaries(dashboardRepository.findByStatusOrderByCreatedAtAsc(WorkOrderStatus.ON_HOLD), now),
                workload,
                now);
    }

    private static List<WorkOrderSummary> summaries(List<? extends WorkOrder> workOrders, LocalDateTime now) {
        return workOrders.stream().map(w -> WorkOrderSummary.from(w, now)).toList();
    }
}
