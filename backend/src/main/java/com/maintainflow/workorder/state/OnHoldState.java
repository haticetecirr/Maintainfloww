package com.maintainflow.workorder.state;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/** On Hold: the supervisor may reassign it with a reason (FR-15). Module 4 adds "resume". */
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
}
