package com.maintainflow.workorder.state;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/** On Hold: the assigned technician resumes the work or the supervisor reassigns it (FR-15, FR-17). */
@Component
public class OnHoldState extends AbstractWorkOrderState {

    @Override
    public WorkOrderStatus status() {
        return WorkOrderStatus.ON_HOLD;
    }

    @Override
    public void assign(TransitionContext ctx) {
        reassign(ctx);
    }

    @Override
    public void resume(TransitionContext ctx) {
        ctx.requireAssignedTechnician();
        ctx.workOrder().setStatus(WorkOrderStatus.IN_PROGRESS);
    }
}
