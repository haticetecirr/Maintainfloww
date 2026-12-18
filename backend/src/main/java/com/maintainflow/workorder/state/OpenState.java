package com.maintainflow.workorder.state;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/** Open: the supervisor assigns a technician (FR-14) or rejects the report (FR-16). */
@Component
public class OpenState extends AbstractWorkOrderState {

    @Override
    public WorkOrderStatus status() {
        return WorkOrderStatus.OPEN;
    }

    @Override
    public void assign(TransitionContext ctx) {
        ctx.workOrder().setAssignedTechnician(ctx.requireTechnician());
        ctx.workOrder().setStatus(WorkOrderStatus.ASSIGNED);
    }

    @Override
    public void reject(TransitionContext ctx) {
        ctx.requireReason();
        ctx.workOrder().setStatus(WorkOrderStatus.REJECTED);
    }
}
