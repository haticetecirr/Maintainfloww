package com.maintainflow.workorder.state;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/** Completed: module 4 adds close and send back. */
@Component
public class CompletedState extends AbstractWorkOrderState {

    @Override
    public WorkOrderStatus status() {
        return WorkOrderStatus.COMPLETED;
    }
}
