package com.maintainflow.workorder.priority;

import java.time.LocalDateTime;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.ProductionImpact;

/**
 * Strategy pattern (SDD Section 5.3): the rules that suggest a priority (FR-12) and turn a
 * priority into a target date (FR-13). Callers depend only on this interface, so another
 * rule set can be plugged in as a new class without changing them.
 */
public interface PriorityStrategy {

    /** Suggested priority of a new fault report (FR-12). The supervisor may change it. */
    Priority suggest(ProductionImpact impact, boolean safetyRisk, Criticality criticality);

    /** Target completion date, counted from the creation time of the work order (FR-13). */
    LocalDateTime targetDate(Priority priority, LocalDateTime createdAt);
}
