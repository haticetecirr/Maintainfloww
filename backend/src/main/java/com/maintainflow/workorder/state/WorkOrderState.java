package com.maintainflow.workorder.state;

import com.maintainflow.workorder.WorkOrderStatus;

/**
 * State pattern (SDD Section 5.1): one method per action on a work order. Each status is one
 * class that allows only the transitions of the FR-17 table; every other action is refused
 * with {@code InvalidTransitionException} and nothing changes.
 * <p>
 * Module 3 implements the review and assignment actions (assign, reassign, reject) and
 * putting a planned work order on hold for an urgent fault (FR-26). Module 4 adds the
 * lifecycle actions (start, resume, complete, close, send back, reopen) here.
 */
public interface WorkOrderState {

    /** The status this state class stands for. */
    WorkOrderStatus status();

    /** Open → Assigned, or reassign: Assigned / In Progress / On Hold → Assigned (FR-14, FR-15). */
    void assign(TransitionContext ctx);

    /** Open → Rejected with a reason (FR-16). */
    void reject(TransitionContext ctx);

    /** In Progress → On Hold with a reason (FR-17, FR-26). */
    void hold(TransitionContext ctx);
}
