package com.maintainflow.equipment;

import java.util.Collection;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.common.exception.NotFoundException;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.WorkOrderType;

/**
 * Calculates the equipment status from its work orders (FR-28, SDD Section 6.3):
 * <ol>
 *   <li>Out of Order if it has an active fault work order (not Closed or Rejected)
 *       with impact Slowed or Production stopped;</li>
 *   <li>otherwise Under Maintenance if a planned work order is In Progress or On Hold;</li>
 *   <li>otherwise Running.</li>
 * </ol>
 * There is no endpoint to set the status by hand. It is called by
 * {@link EquipmentStatusListener} after every work order event.
 */
@Service
@Transactional
public class EquipmentStatusService {

    private final EquipmentRepository equipmentRepository;
    private final EquipmentWorkOrderRepository workOrders;

    public EquipmentStatusService(EquipmentRepository equipmentRepository, EquipmentWorkOrderRepository workOrders) {
        this.equipmentRepository = equipmentRepository;
        this.workOrders = workOrders;
    }

    /**
     * Recalculates and stores the status of the equipment. Returns the new status.
     * The equipment is loaded again so that the change is saved even if the caller holds a
     * detached copy.
     */
    public EquipmentStatus recalculate(Long equipmentId) {
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new NotFoundException("Equipment", equipmentId));
        EquipmentStatus status = decide(workOrders.findActive(equipmentId));
        equipment.setStatus(status);
        return status;
    }

    /** The FR-28 rule itself, without database access, so it can be unit tested. */
    static EquipmentStatus decide(Collection<? extends WorkOrder> workOrders) {
        boolean outOfOrder = workOrders.stream()
                .filter(WorkOrder::isActive)
                .anyMatch(EquipmentStatusService::stopsOrSlowsProduction);
        if (outOfOrder) {
            return EquipmentStatus.OUT_OF_ORDER;
        }
        boolean underMaintenance = workOrders.stream()
                .anyMatch(w -> w.getType() == WorkOrderType.PLANNED
                        && (w.getStatus() == WorkOrderStatus.IN_PROGRESS || w.getStatus() == WorkOrderStatus.ON_HOLD));
        return underMaintenance ? EquipmentStatus.UNDER_MAINTENANCE : EquipmentStatus.RUNNING;
    }

    private static boolean stopsOrSlowsProduction(WorkOrder workOrder) {
        return workOrder instanceof FaultWorkOrder fault
                && (fault.getImpact() == ProductionImpact.SLOWED || fault.getImpact() == ProductionImpact.STOPPED);
    }
}
