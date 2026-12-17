package com.maintainflow.equipment;

/**
 * Set by the supervisor; critical equipment raises the suggested priority (FR-12)
 * and lowers the repeated-failure threshold (FR-31).
 */
public enum Criticality {
    CRITICAL,
    NORMAL
}
