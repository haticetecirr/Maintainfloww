package com.maintainflow.workorder;

/**
 * The two kinds of work order. The value is also the discriminator column "type".
 */
public enum WorkOrderType {
    FAULT,
    PLANNED
}
