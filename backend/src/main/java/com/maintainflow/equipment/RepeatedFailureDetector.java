package com.maintainflow.equipment;

import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

/**
 * Repeated-failure rule (FR-31, SDD Section 6.4): equipment is flagged when it has
 * 3 or more fault work orders in the last 90 days, or 2 or more if it is critical.
 * Rejected reports are not counted (see {@link EquipmentWorkOrderRepository}).
 */
@Component
public class RepeatedFailureDetector {

    public static final int WINDOW_DAYS = 90;
    public static final int THRESHOLD_NORMAL = 3;
    public static final int THRESHOLD_CRITICAL = 2;

    /** Start of the 90-day window. */
    public LocalDateTime windowStart(LocalDateTime now) {
        return now.minusDays(WINDOW_DAYS);
    }

    public int threshold(Criticality criticality) {
        return criticality == Criticality.CRITICAL ? THRESHOLD_CRITICAL : THRESHOLD_NORMAL;
    }

    public boolean isRepeatedFailure(Criticality criticality, long faultCount) {
        return faultCount >= threshold(criticality);
    }
}
