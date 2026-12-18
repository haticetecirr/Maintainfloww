package com.maintainflow.workorder.state;

import java.util.Objects;

import com.maintainflow.common.exception.InvalidTransitionException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.user.User;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderStatus;

/**
 * Refuses every action by default. Each concrete state overrides only the actions it allows,
 * so the FR-17 transition table is written in exactly one place.
 */
public abstract class AbstractWorkOrderState implements WorkOrderState {

    @Override
    public void assign(TransitionContext ctx) {
        throw invalid("assign");
    }

    @Override
    public void reject(TransitionContext ctx) {
        throw invalid("reject");
    }

    @Override
    public void start(TransitionContext ctx) {
        throw invalid("start");
    }

    @Override
    public void hold(TransitionContext ctx) {
        throw invalid("hold");
    }

    @Override
    public void resume(TransitionContext ctx) {
        throw invalid("resume");
    }

    @Override
    public void complete(TransitionContext ctx) {
        throw invalid("complete");
    }

    @Override
    public void close(TransitionContext ctx) {
        throw invalid("close");
    }

    @Override
    public void sendBack(TransitionContext ctx) {
        throw invalid("sendBack");
    }

    @Override
    public void reopen(TransitionContext ctx) {
        throw invalid("reopen");
    }

    protected InvalidTransitionException invalid(String action) {
        return new InvalidTransitionException("Action '" + action + "' is not allowed when the status is " + status());
    }

    /**
     * Reassign (FR-15): another technician and a mandatory reason. The work order goes back to
     * Assigned so that the new technician starts it again; all notes are kept.
     */
    protected void reassign(TransitionContext ctx) {
        ctx.requireReason();
        User technician = ctx.requireTechnician();
        WorkOrder wo = ctx.workOrder();
        if (wo.getAssignedTechnician() != null
                && Objects.equals(wo.getAssignedTechnician().getId(), technician.getId())) {
            throw new ValidationException("technicianId", "SameTechnician",
                    "The work order is already assigned to this technician");
        }
        wo.setAssignedTechnician(technician);
        wo.setStatus(WorkOrderStatus.ASSIGNED);
    }
}
