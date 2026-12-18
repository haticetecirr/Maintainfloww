package com.maintainflow.workorder.state;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/** Assigned: the supervisor may reassign it with a reason (FR-15). Module 4 adds "start". */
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
}
