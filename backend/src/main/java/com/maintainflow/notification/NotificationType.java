package com.maintainflow.notification;

/**
 * Why a user is notified (FR-29). The frontend shows a Turkish text for each type.
 */
public enum NotificationType {
    /** A new fault was reported (supervisors; Urgent ones are highlighted). */
    NEW_FAULT,
    /** The daily job created a planned maintenance work order (supervisors). */
    PM_CREATED,
    /** A work order was assigned to the technician (the new technician). */
    ASSIGNED,
    /** A work order was taken from the technician and given to someone else (the previous technician). */
    UNASSIGNED,
    /** The priority of the technician's work order changed. */
    PRIORITY_CHANGED,
    /** A technician completed a work order (supervisors). */
    COMPLETED,
    /** The operator's report was closed. */
    CLOSED,
    /** The operator's report was rejected. */
    REJECTED,
    /** A closed work order was reopened (the assigned technician). */
    REOPENED,
    /** The target date passed (the assigned technician and the supervisors). */
    TARGET_DATE_PASSED
}
