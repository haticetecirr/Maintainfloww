package com.maintainflow.maintenance;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;

/** FR-25: only a planned work order that reaches Completed updates the maintenance dates (Observer). */
class PlannedMaintenanceListenerTest {

    private final PlannedMaintenanceService service = mock(PlannedMaintenanceService.class);
    private final PlannedMaintenanceListener listener = new PlannedMaintenanceListener(service);
    private final Equipment equipment = new Equipment("KNV-06", "Konveyör", EquipmentCategory.CONVEYOR, "Montaj Holü",
            Criticality.NORMAL, 120);

    @Test
    void plannedWorkOrderCompletedUpdatesDates() {
        PlannedWorkOrder pm = new PlannedWorkOrder(equipment, LocalDate.of(2026, 12, 18));
        listener.on(new WorkOrderEvent(WorkOrderEventType.STATUS_CHANGED, pm, null,
                WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.COMPLETED, null));
        verify(service).recordCompletion(pm);
    }

    @Test
    void otherStatusChangesAreIgnored() {
        PlannedWorkOrder pm = new PlannedWorkOrder(equipment, LocalDate.of(2026, 12, 18));
        listener.on(new WorkOrderEvent(WorkOrderEventType.STATUS_CHANGED, pm, null,
                WorkOrderStatus.ASSIGNED, WorkOrderStatus.IN_PROGRESS, null));
        listener.on(new WorkOrderEvent(WorkOrderEventType.STATUS_CHANGED, pm, null,
                WorkOrderStatus.COMPLETED, WorkOrderStatus.CLOSED, null));
        listener.on(WorkOrderEvent.of(WorkOrderEventType.CREATED, pm, null));
        verify(service, never()).recordCompletion(any());
    }

    @Test
    void completedFaultWorkOrderIsIgnored() {
        FaultWorkOrder fault = new FaultWorkOrder(equipment, null, "Bant kayıyor", "Açıklama",
                ProductionImpact.SLOWED, false);
        listener.on(new WorkOrderEvent(WorkOrderEventType.STATUS_CHANGED, fault, null,
                WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.COMPLETED, null));
        verify(service, never()).recordCompletion(any());
    }
}
