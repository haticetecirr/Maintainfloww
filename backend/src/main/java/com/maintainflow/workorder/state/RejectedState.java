package com.maintainflow.workorder.state;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/** Rejected: final, no action is allowed (FR-16). */
@Component
public class RejectedState extends AbstractWorkOrderState {

    @Override
    public WorkOrderStatus status() {
        return WorkOrderStatus.REJECTED;
    }
}
