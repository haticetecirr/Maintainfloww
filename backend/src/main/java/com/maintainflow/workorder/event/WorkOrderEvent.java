package com.maintainflow.workorder.event;

import com.maintainflow.user.User;
import com.maintainflow.workorder.WorkOrder;

/**
 * Published after every work order change (Observer pattern, SDD Section 5.2).
 * <p>
 * The work order services and the scheduler publish it with Spring's
 * {@code ApplicationEventPublisher}; they do not know who listens. Listeners
 * ({@code EquipmentStatusListener}, and later the audit and notification listeners)
 * use {@code @EventListener} and run synchronously in the same transaction.
 *
 * <pre>
 * events.publishEvent(new WorkOrderEvent(
 *         WorkOrderEventType.STATUS_CHANGED, wo, actor, oldStatus, wo.getStatus(), reason));
 * </pre>
 *
 * @param actor    the user who made the change; {@code null} for the scheduler
 * @param oldValue previous value (status, priority, technician, date), may be {@code null}
 * @param newValue new value, may be {@code null}
 * @param reason   reason entered by the user, if any
 */
public record WorkOrderEvent(WorkOrderEventType type, WorkOrder workOrder, User actor,
                             Object oldValue, Object newValue, String reason) {

    /** Short form for events without old/new value or reason, for example CREATED. */
    public static WorkOrderEvent of(WorkOrderEventType type, WorkOrder workOrder, User actor) {
        return new WorkOrderEvent(type, workOrder, actor, null, null, null);
    }
}
