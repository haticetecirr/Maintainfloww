package com.maintainflow.workorder.state;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/** Closed: module 4 adds reopen (FR-18). */
@Component
public class ClosedState extends AbstractWorkOrderState {

    @Override
    public WorkOrderStatus status() {
        return WorkOrderStatus.CLOSED;
    }
}
