package com.maintainflow.equipment;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionTemplate;

import com.maintainflow.support.IntegrationTest;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;

/**
 * FR-28 with the Observer pattern: a published {@link WorkOrderEvent} updates the equipment
 * status in the same transaction, the way the work order modules will use it.
 */
class EquipmentStatusListenerIntegrationTest extends IntegrationTest {

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private TransactionTemplate tx;

    private Equipment newEquipment() {
        Equipment e = new Equipment("OBS-" + (System.nanoTime() % 1_000_000_000L), "Makine",
                EquipmentCategory.CNC, "Hol A", Criticality.NORMAL, 30);
        return equipmentRepository.save(e);
    }

    /** Changes the status of a work order and publishes the event, like WorkOrderService will. */
    private void changeStatus(Long workOrderId, WorkOrderStatus newStatus, User actor) {
        tx.executeWithoutResult(s -> {
            WorkOrder wo = workOrderRepository.findById(workOrderId).orElseThrow();
            WorkOrderStatus old = wo.getStatus();
            wo.setStatus(newStatus);
            events.publishEvent(new WorkOrderEvent(WorkOrderEventType.STATUS_CHANGED, wo, actor, old, newStatus, null));
        });
    }

    private EquipmentStatus statusOf(Equipment e) {
        return equipmentRepository.findById(e.getId()).orElseThrow().getStatus();
    }

    @Test
    void faultThatStopsProductionPutsEquipmentOutOfOrderUntilClosed() {  // TC-FR-28-11
        User operator = createUser(Role.OPERATOR);
        Equipment e = newEquipment();

        Long id = tx.execute(s -> {
            FaultWorkOrder wo = new FaultWorkOrder(e, operator, "Motor durdu", "d", ProductionImpact.STOPPED, false);
            wo.setPriority(Priority.URGENT);
            workOrderRepository.save(wo);
            events.publishEvent(WorkOrderEvent.of(WorkOrderEventType.CREATED, wo, operator));
            return wo.getId();
        });
        assertThat(statusOf(e)).isEqualTo(EquipmentStatus.OUT_OF_ORDER);

        changeStatus(id, WorkOrderStatus.COMPLETED, operator);
        assertThat(statusOf(e)).isEqualTo(EquipmentStatus.OUT_OF_ORDER);  // still active until closed

        changeStatus(id, WorkOrderStatus.CLOSED, operator);
        assertThat(statusOf(e)).isEqualTo(EquipmentStatus.RUNNING);
    }

    @Test
    void plannedMaintenanceInProgressPutsEquipmentUnderMaintenance() {  // TC-FR-28-12
        User technician = createUser(Role.TECHNICIAN);
        Equipment e = newEquipment();
        PlannedWorkOrder pm = new PlannedWorkOrder(e, LocalDate.now());
        pm.setPriority(Priority.MEDIUM);
        Long id = workOrderRepository.save(pm).getId();

        changeStatus(id, WorkOrderStatus.IN_PROGRESS, technician);
        assertThat(statusOf(e)).isEqualTo(EquipmentStatus.UNDER_MAINTENANCE);

        changeStatus(id, WorkOrderStatus.ON_HOLD, technician);
        assertThat(statusOf(e)).isEqualTo(EquipmentStatus.UNDER_MAINTENANCE);

        changeStatus(id, WorkOrderStatus.COMPLETED, technician);
        assertThat(statusOf(e)).isEqualTo(EquipmentStatus.RUNNING);
    }
}
