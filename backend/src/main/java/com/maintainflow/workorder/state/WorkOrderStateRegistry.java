package com.maintainflow.workorder.state;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.maintainflow.workorder.WorkOrderStatus;

/**
 * Returns the state object for a status. The service never checks the status itself; it calls
 * {@code registry.stateOf(wo.getStatus()).assign(ctx)} (SDD Section 5.1).
 */
@Component
public class WorkOrderStateRegistry {

    private final Map<WorkOrderStatus, WorkOrderState> states = new EnumMap<>(WorkOrderStatus.class);

    public WorkOrderStateRegistry(List<WorkOrderState> allStates) {
        for (WorkOrderState state : allStates) {
            states.put(state.status(), state);
        }
        for (WorkOrderStatus status : WorkOrderStatus.values()) {
            if (!states.containsKey(status)) {
                throw new IllegalStateException("No state class for status " + status);
            }
        }
    }

    public WorkOrderState stateOf(WorkOrderStatus status) {
        return states.get(status);
    }
}
