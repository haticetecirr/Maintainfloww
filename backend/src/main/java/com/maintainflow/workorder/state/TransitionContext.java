package com.maintainflow.workorder.state;

import java.util.Objects;

import com.maintainflow.common.exception.ForbiddenException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.workorder.WorkOrder;

/**
 * Everything a state class needs to carry out one action: the work order, who acts, the
 * reason entered (if any) and, for assignments, the chosen technician.
 * The small {@code require...} helpers keep the checks in the state classes short.
 */
public record TransitionContext(WorkOrder workOrder, User actor, String reason, User technician) {

    public static TransitionContext of(WorkOrder workOrder, User actor, String reason) {
        return new TransitionContext(workOrder, actor, reason, null);
    }

    /** A reason is mandatory for rejecting, reassigning and putting on hold (FR-15, FR-16). */
    public String requireReason() {
        if (reason == null || reason.isBlank()) {
            throw new ValidationException("reason", "NotBlank", "A reason is required");
        }
        return reason.trim();
    }

    public User requireTechnician() {
        if (technician == null) {
            throw new ValidationException("technicianId", "NotNull", "A technician must be selected");
        }
        return technician;
    }

    /** Only the assigned technician or a supervisor may do this (SRS Section 4). */
    public void requireAssignedTechnicianOrSupervisor() {
        if (actor.getRole() == Role.SUPERVISOR) {
            return;
        }
        User assigned = workOrder.getAssignedTechnician();
        if (assigned == null || !Objects.equals(assigned.getId(), actor.getId())) {
            throw new ForbiddenException("Only the assigned technician or a supervisor may do this");
        }
    }
}
