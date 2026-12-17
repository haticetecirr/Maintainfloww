package com.maintainflow.equipment;

/**
 * Equipment status. It is calculated by the system after every work order change
 * and can never be edited by hand (FR-28).
 */
public enum EquipmentStatus {
    RUNNING,
    UNDER_MAINTENANCE,
    OUT_OF_ORDER
}
