package com.maintainflow.workorder.state;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/**
 * In Progress: reassign with a reason (FR-15) or put on hold with a reason (FR-17), for example
 * when an urgent fault interrupts planned maintenance (FR-26). Module 4 adds "complete".
 */
@Component
public class InProgressState extends AbstractWorkOrderState {

    @Override
    public WorkOrderStatus status() {
        return WorkOrderStatus.IN_PROGRESS;
    }

    @Override
    public void assign(TransitionContext ctx) {
        reassign(ctx);
    }

    @Override
    public void hold(TransitionContext ctx) {
        ctx.requireAssignedTechnicianOrSupervisor();
        ctx.requireReason();
        ctx.workOrder().setStatus(WorkOrderStatus.ON_HOLD);
    }
}
