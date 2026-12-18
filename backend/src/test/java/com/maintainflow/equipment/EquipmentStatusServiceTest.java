package com.maintainflow.equipment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrderStatus;

/**
 * Unit tests of the automatic equipment status rule (FR-28).
 */
@ExtendWith(MockitoExtension.class)
class EquipmentStatusServiceTest {

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private EquipmentWorkOrderRepository workOrders;

    private final Equipment equipment = new Equipment("CNC-01", "CNC", EquipmentCategory.CNC, "Hall A",
            Criticality.NORMAL, 30);

    private FaultWorkOrder fault(ProductionImpact impact, WorkOrderStatus status) {
        FaultWorkOrder wo = new FaultWorkOrder(equipment, null, "t", "d", impact, false);
        wo.setStatus(status);
        return wo;
    }

    private PlannedWorkOrder planned(WorkOrderStatus status) {
        PlannedWorkOrder wo = new PlannedWorkOrder(equipment, LocalDate.now());
        wo.setStatus(status);
        return wo;
    }

    @Test
    void noWorkOrdersMeansRunning() {  // TC-FR-28-1
        assertThat(EquipmentStatusService.decide(List.of())).isEqualTo(EquipmentStatus.RUNNING);
    }

    @Test
    void activeFaultThatStopsOrSlowsProductionMeansOutOfOrder() {  // TC-FR-28-2
        for (WorkOrderStatus status : WorkOrderStatus.values()) {
            if (status.isFinal()) {
                continue;
            }
            assertThat(EquipmentStatusService.decide(List.of(fault(ProductionImpact.STOPPED, status))))
                    .as(status.name()).isEqualTo(EquipmentStatus.OUT_OF_ORDER);
            assertThat(EquipmentStatusService.decide(List.of(fault(ProductionImpact.SLOWED, status))))
                    .as(status.name()).isEqualTo(EquipmentStatus.OUT_OF_ORDER);
        }
    }

    @Test
    void faultWithoutProductionImpactKeepsEquipmentRunning() {  // TC-FR-28-3
        assertThat(EquipmentStatusService.decide(List.of(fault(ProductionImpact.NO_IMPACT, WorkOrderStatus.IN_PROGRESS))))
                .isEqualTo(EquipmentStatus.RUNNING);
    }

    @Test
    void closedOrRejectedFaultsAreIgnored() {  // TC-FR-28-4
        assertThat(EquipmentStatusService.decide(List.of(
                fault(ProductionImpact.STOPPED, WorkOrderStatus.CLOSED),
                fault(ProductionImpact.STOPPED, WorkOrderStatus.REJECTED))))
                .isEqualTo(EquipmentStatus.RUNNING);
    }

    @Test
    void plannedWorkInProgressOrOnHoldMeansUnderMaintenance() {  // TC-FR-28-5
        assertThat(EquipmentStatusService.decide(List.of(planned(WorkOrderStatus.IN_PROGRESS))))
                .isEqualTo(EquipmentStatus.UNDER_MAINTENANCE);
        assertThat(EquipmentStatusService.decide(List.of(planned(WorkOrderStatus.ON_HOLD))))
                .isEqualTo(EquipmentStatus.UNDER_MAINTENANCE);
    }

    @Test
    void plannedWorkThatHasNotStartedKeepsEquipmentRunning() {  // TC-FR-28-6
        assertThat(EquipmentStatusService.decide(List.of(planned(WorkOrderStatus.OPEN), planned(WorkOrderStatus.ASSIGNED),
                planned(WorkOrderStatus.COMPLETED))))
                .isEqualTo(EquipmentStatus.RUNNING);
    }

    @Test
    void outOfOrderWinsOverUnderMaintenance() {  // TC-FR-28-7 (FR-26: urgent fault during planned maintenance)
        assertThat(EquipmentStatusService.decide(List.of(planned(WorkOrderStatus.ON_HOLD),
                fault(ProductionImpact.STOPPED, WorkOrderStatus.IN_PROGRESS))))
                .isEqualTo(EquipmentStatus.OUT_OF_ORDER);
    }

    @Test
    void recalculateStoresTheStatusOnTheEquipment() {  // TC-FR-28-8
        ReflectionTestUtils.setField(equipment, "id", 5L);
        when(equipmentRepository.findById(5L)).thenReturn(java.util.Optional.of(equipment));
        when(workOrders.findActive(5L)).thenReturn(List.of(fault(ProductionImpact.STOPPED, WorkOrderStatus.OPEN)));

        EquipmentStatus result = new EquipmentStatusService(equipmentRepository, workOrders).recalculate(5L);

        assertThat(result).isEqualTo(EquipmentStatus.OUT_OF_ORDER);
        assertThat(equipment.getStatus()).isEqualTo(EquipmentStatus.OUT_OF_ORDER);
    }
}
