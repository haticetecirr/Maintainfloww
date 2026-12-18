package com.maintainflow.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.maintainflow.dashboard.dto.DashboardResponse;
import com.maintainflow.equipment.EquipmentService;
import com.maintainflow.user.Specialty;
import com.maintainflow.workorder.WorkOrderStatus;

/** FR-30: which statuses and dates the dashboard figures use (no database). */
class DashboardServiceTest {

    private final DashboardRepository repository = mock(DashboardRepository.class);
    private final EquipmentService equipmentService = mock(EquipmentService.class);
    private final DashboardService service = new DashboardService(repository, equipmentService);
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 18, 9, 30);

    @Test
    void openAndOverdueCountOnlyPendingWork() {
        when(repository.countByStatusIn(DashboardService.PENDING)).thenReturn(12L);
        when(repository.countOverdue(DashboardService.PENDING, now)).thenReturn(3L);

        DashboardResponse d = service.build(now);

        assertThat(d.openWorkOrders()).isEqualTo(12);
        assertThat(d.overdueWorkOrders()).isEqualTo(3);
        assertThat(DashboardService.PENDING).containsExactly(WorkOrderStatus.OPEN, WorkOrderStatus.ASSIGNED,
                WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.ON_HOLD);
        assertThat(d.generatedAt()).isEqualTo(now);
    }

    @Test
    void plannedMaintenanceDueMeansTodayToSevenDaysAhead() {
        service.build(now);
        verify(repository).findPlannedDueBetween(DashboardService.PENDING, LocalDate.of(2026, 12, 18),
                LocalDate.of(2026, 12, 25));
        verify(repository).findOverduePlanned(DashboardService.PENDING, now);
        verify(repository).findByStatusOrderByCreatedAtAsc(WorkOrderStatus.ON_HOLD);
        verify(equipmentService).findRepeatedFailures();
    }

    @Test
    void workloadRowsBecomeTechnicianWorkload() {
        when(repository.countOpenPerTechnician(DashboardService.TECHNICIAN_OPEN)).thenReturn(List.of(
                new Object[] {4L, "Cem Yavuz", Specialty.MECHANICAL, 3L},
                new Object[] {5L, "Selin Kaplan", Specialty.ELECTRICAL, 0L}));

        DashboardResponse d = service.build(now);

        assertThat(d.technicianWorkload()).hasSize(2);
        assertThat(d.technicianWorkload().get(0).fullName()).isEqualTo("Cem Yavuz");
        assertThat(d.technicianWorkload().get(0).openWorkOrders()).isEqualTo(3);
        assertThat(d.technicianWorkload().get(1).specialty()).isEqualTo(Specialty.ELECTRICAL);
        assertThat(DashboardService.TECHNICIAN_OPEN).doesNotContain(WorkOrderStatus.OPEN, WorkOrderStatus.COMPLETED);
    }
}
