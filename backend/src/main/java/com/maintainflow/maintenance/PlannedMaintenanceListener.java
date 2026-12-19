package com.maintainflow.maintenance;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;

/**
 * Observer (SDD Section 5.2): when a planned work order reaches Completed, the equipment's
 * maintenance dates are updated (FR-25). The lifecycle module does not know about this listener.
 * It runs in the same transaction as the status change.
 */
@Component
public class PlannedMaintenanceListener {

    private final PlannedMaintenanceService maintenanceService;

    public PlannedMaintenanceListener(PlannedMaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @EventListener
    public void on(WorkOrderEvent event) {
        if (event.type() == WorkOrderEventType.STATUS_CHANGED && event.newValue() == WorkOrderStatus.COMPLETED
                && event.workOrder() instanceof PlannedWorkOrder pm) {
            maintenanceService.recordCompletion(pm);
        }
    }
}
