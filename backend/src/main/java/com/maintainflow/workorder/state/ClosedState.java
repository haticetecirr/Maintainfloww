package com.maintainflow.workorder.state;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/**
 * Closed: final unless a supervisor reopens it with a reason (FR-18). The work order goes back to
 * the same technician as Assigned and its reopen count goes up by one. The earlier work record
 * is kept so the technician sees what was done before.
 */
@Component
public class ClosedState extends AbstractWorkOrderState {

    @Override
    public WorkOrderStatus status() {
        return WorkOrderStatus.CLOSED;
    }

    @Override
    public void reopen(TransitionContext ctx) {
        ctx.requireSupervisor();
        ctx.requireReason();
        ctx.workOrder().setStatus(WorkOrderStatus.ASSIGNED);
        ctx.workOrder().incrementReopenCount();
        ctx.workOrder().setCompletedAt(null);
        ctx.workOrder().setClosedAt(null);
    }
}
