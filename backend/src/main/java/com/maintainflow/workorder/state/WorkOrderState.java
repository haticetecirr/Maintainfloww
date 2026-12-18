package com.maintainflow.workorder.state;

import com.maintainflow.workorder.WorkOrderStatus;

/**
 * State pattern (SDD Section 5.1): one method per action on a work order. Each status is one
 * class that allows only the transitions of the FR-17 table; every other action is refused
 * with {@code InvalidTransitionException} and nothing changes.
 * <p>
 * Module 3 implements the review and assignment actions (assign, reassign, reject) and
 * putting a planned work order on hold for an urgent fault (FR-26). Module 4 implements the
 * lifecycle actions (start, hold, resume, complete, close, send back, reopen).
 */
public interface WorkOrderState {

    /** The status this state class stands for. */
    WorkOrderStatus status();

    /** Open → Assigned, or reassign: Assigned / In Progress / On Hold → Assigned (FR-14, FR-15). */
    void assign(TransitionContext ctx);

    /** Open → Rejected with a reason (FR-16). */
    void reject(TransitionContext ctx);

    /** Assigned → In Progress by the assigned technician, one tap (FR-17). */
    void start(TransitionContext ctx);

    /** In Progress → On Hold with a reason, by the assigned technician or a supervisor (FR-17, FR-26). */
    void hold(TransitionContext ctx);

    /** On Hold → In Progress by the assigned technician (FR-17). */
    void resume(TransitionContext ctx);

    /** In Progress → Completed by the assigned technician when the work record is complete (FR-21). */
    void complete(TransitionContext ctx);

    /** Completed → Closed by a supervisor after checking the work (FR-17). */
    void close(TransitionContext ctx);

    /** Completed → In Progress by a supervisor with a reason: the problem continues (FR-17). */
    void sendBack(TransitionContext ctx);

    /** Closed → Assigned (same technician) by a supervisor with a reason (FR-18). */
    void reopen(TransitionContext ctx);
}
