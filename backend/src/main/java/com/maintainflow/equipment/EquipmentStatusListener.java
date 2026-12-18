package com.maintainflow.equipment;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.maintainflow.workorder.event.WorkOrderEvent;

/**
 * Observer (SDD Section 5.2): keeps the equipment status up to date after every work order
 * event (FR-28). The work order services only publish a {@link WorkOrderEvent}; they do not
 * know that this listener exists.
 * <p>
 * {@code @EventListener} runs synchronously in the publisher's transaction, so the status
 * is saved together with the work order change.
 */
@Component
public class EquipmentStatusListener {

    private final EquipmentStatusService statusService;

    public EquipmentStatusListener(EquipmentStatusService statusService) {
        this.statusService = statusService;
    }

    @EventListener
    public void on(WorkOrderEvent event) {
        statusService.recalculate(event.workOrder().getEquipment().getId());
    }
}
