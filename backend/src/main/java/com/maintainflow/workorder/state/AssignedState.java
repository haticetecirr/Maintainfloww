package com.maintainflow.workorder.state;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/** Assigned: the assigned technician starts the work (one tap) or the supervisor reassigns it (FR-15, FR-17). */
@Component
public class AssignedState extends AbstractWorkOrderState {

    @Override
    public WorkOrderStatus status() {
        return WorkOrderStatus.ASSIGNED;
    }

    @Override
    public void assign(TransitionContext ctx) {
        reassign(ctx);
    }

    @Override
    public void start(TransitionContext ctx) {
        ctx.requireAssignedTechnician();
        ctx.workOrder().setStatus(WorkOrderStatus.IN_PROGRESS);
    }
}
