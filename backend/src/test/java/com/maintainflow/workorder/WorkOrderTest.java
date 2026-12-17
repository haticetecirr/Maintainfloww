package com.maintainflow.workorder;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;

/**
 * Unit tests of the shared work order entity rules used by the other modules.
 */
class WorkOrderTest {

    private final Equipment equipment = new Equipment("CNC-01", "CNC", EquipmentCategory.CNC, "Hall A",
            Criticality.NORMAL, 30);

    @Test
    void newWorkOrdersStartOpenAndKeepTheirType() {
        FaultWorkOrder fault = new FaultWorkOrder(equipment, null, "t", "d", ProductionImpact.SLOWED, false);
        PlannedWorkOrder planned = new PlannedWorkOrder(equipment, LocalDate.of(2027, 1, 10));

        assertThat(fault.getStatus()).isEqualTo(WorkOrderStatus.OPEN);
        assertThat(fault.getType()).isEqualTo(WorkOrderType.FAULT);
        assertThat(planned.getType()).isEqualTo(WorkOrderType.PLANNED);
        assertThat(planned.getOriginalPlannedDate()).isEqualTo(planned.getPlannedDate());
        assertThat(fault.getCreatedAt()).isNotNull();
    }

    @Test
    void closedAndRejectedAreNotActive() {
        FaultWorkOrder wo = new FaultWorkOrder(equipment, null, "t", "d", ProductionImpact.SLOWED, false);
        for (WorkOrderStatus status : WorkOrderStatus.values()) {
            wo.setStatus(status);
            boolean expected = status != WorkOrderStatus.CLOSED && status != WorkOrderStatus.REJECTED;
            assertThat(wo.isActive()).as(status.name()).isEqualTo(expected);
        }
    }

    @Test
    void overdueOnlyWhilePendingAndPastTargetDate() {
        LocalDateTime now = LocalDateTime.of(2027, 1, 10, 12, 0);
        FaultWorkOrder wo = new FaultWorkOrder(equipment, null, "t", "d", ProductionImpact.SLOWED, false);
        wo.setTargetDate(now.minusHours(1));

        wo.setStatus(WorkOrderStatus.IN_PROGRESS);
        assertThat(wo.isOverdue(now)).isTrue();

        wo.setStatus(WorkOrderStatus.COMPLETED);
        assertThat(wo.isOverdue(now)).isFalse();

        wo.setStatus(WorkOrderStatus.ASSIGNED);
        wo.setTargetDate(now.plusHours(1));
        assertThat(wo.isOverdue(now)).isFalse();
    }
}
