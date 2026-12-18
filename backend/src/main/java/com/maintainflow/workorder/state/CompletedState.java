package com.maintainflow.workorder.state;

import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/**
 * Completed: the supervisor checks the work and closes it, or sends it back to the technician
 * with a reason when the problem continues (FR-17). The work record is kept in both cases.
 */
@Component
public class CompletedState extends AbstractWorkOrderState {

    @Override
    public WorkOrderStatus status() {
        return WorkOrderStatus.COMPLETED;
    }

    @Override
    public void close(TransitionContext ctx) {
        ctx.requireSupervisor();
        ctx.workOrder().setStatus(WorkOrderStatus.CLOSED);
        ctx.workOrder().setClosedAt(LocalDateTime.now());
    }

    @Override
    public void sendBack(TransitionContext ctx) {
        ctx.requireSupervisor();
        ctx.requireReason();
        ctx.workOrder().setStatus(WorkOrderStatus.IN_PROGRESS);
        ctx.workOrder().setCompletedAt(null);
    }
}
