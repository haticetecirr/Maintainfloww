package com.maintainflow.workorder;

/**
 * Work order statuses (SRS 6.5). Fault and planned work orders share this status model.
 */
public enum WorkOrderStatus {
    OPEN,
    ASSIGNED,
    IN_PROGRESS,
    ON_HOLD,
    COMPLETED,
    CLOSED,
    REJECTED;

    /** True while work is still expected: Open, Assigned, In Progress or On Hold (FR-24). */
    public boolean isPending() {
        return this == OPEN || this == ASSIGNED || this == IN_PROGRESS || this == ON_HOLD;
    }

    /** True for statuses that end the work order: Closed or Rejected (FR-28). */
    public boolean isFinal() {
        return this == CLOSED || this == REJECTED;
    }
}
