package com.maintainflow.workorder.event;

/**
 * What happened to a work order (SDD Section 5.2).
 */
public enum WorkOrderEventType {
    CREATED,
    STATUS_CHANGED,
    PRIORITY_CHANGED,
    ASSIGNED,
    REASSIGNED,
    REOPENED,
    PLANNED_DATE_CHANGED,
    TARGET_DATE_PASSED
}
