package com.maintainflow.workorder.factory;

import java.time.LocalDate;

import org.springframework.stereotype.Component;

import com.maintainflow.equipment.Equipment;
import com.maintainflow.user.User;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.priority.PriorityStrategy;

/**
 * Factory pattern (SDD Section 5.4): the only place where new work orders are built.
 * Every work order it returns starts valid: status Open, a priority and a target date (FR-11).
 */
@Component
public class WorkOrderFactory {

    private final PriorityStrategy priorityStrategy;

    public WorkOrderFactory(PriorityStrategy priorityStrategy) {
        this.priorityStrategy = priorityStrategy;
    }

    /**
     * A fault work order from an operator's report (FR-7, FR-11). The priority is the system's
     * suggestion (FR-12) and the target date is counted from the creation time (FR-13).
     */
    public FaultWorkOrder createFaultWorkOrder(FaultReportCommand cmd, Equipment equipment, User reporter) {
        FaultWorkOrder wo = new FaultWorkOrder(equipment, reporter, cmd.title().trim(),
                cmd.description().trim(), cmd.impact(), cmd.safetyRisk());
        Priority priority = priorityStrategy.suggest(cmd.impact(), cmd.safetyRisk(), equipment.getCriticality());
        wo.setPriority(priority);
        wo.setTargetDate(priorityStrategy.targetDate(priority, wo.getCreatedAt()));
        return wo;
    }

    /**
     * A planned maintenance work order for the daily scheduler (FR-23): priority Medium and the
     * planned date as target date (end of that day).
     */
    public PlannedWorkOrder createPlannedWorkOrder(Equipment equipment, LocalDate plannedDate) {
        PlannedWorkOrder wo = new PlannedWorkOrder(equipment, plannedDate);
        wo.setPriority(Priority.MEDIUM);
        wo.setTargetDate(plannedDate.atTime(23, 59));
        return wo;
    }
}
