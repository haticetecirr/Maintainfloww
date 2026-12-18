package com.maintainflow.workorder.state;

import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/**
 * In Progress: reassign with a reason (FR-15), put on hold with a reason (FR-17), for example
 * when an urgent fault interrupts planned maintenance (FR-26), or complete when the work record
 * is filled in (FR-21).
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

    @Override
    public void complete(TransitionContext ctx) {
        ctx.requireAssignedTechnician();
        ctx.workOrder().requireCompletionFields();
        ctx.workOrder().setStatus(WorkOrderStatus.COMPLETED);
        ctx.workOrder().setCompletedAt(LocalDateTime.now());
    }
}
