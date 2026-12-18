package com.maintainflow.workorder.priority;

import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.ProductionImpact;

/**
 * The priority rules of the SRS (FR-12, FR-13):
 * <ul>
 *   <li>Production stopped or safety risk = Urgent</li>
 *   <li>Slowed or quality loss = High on critical equipment, Medium otherwise</li>
 *   <li>No impact = Low</li>
 * </ul>
 * Target times: Urgent 1 day, High 3 days, Medium 7 days, Low 14 days.
 */
@Component
public class ImpactBasedPriorityStrategy implements PriorityStrategy {

    @Override
    public Priority suggest(ProductionImpact impact, boolean safetyRisk, Criticality criticality) {
        if (impact == ProductionImpact.STOPPED || safetyRisk) {
            return Priority.URGENT;
        }
        if (impact == ProductionImpact.SLOWED) {
            return criticality == Criticality.CRITICAL ? Priority.HIGH : Priority.MEDIUM;
        }
        return Priority.LOW;
    }

    @Override
    public LocalDateTime targetDate(Priority priority, LocalDateTime createdAt) {
        int days = switch (priority) {
            case URGENT -> 1;
            case HIGH -> 3;
            case MEDIUM -> 7;
            case LOW -> 14;
        };
        return createdAt.plusDays(days);
    }
}
