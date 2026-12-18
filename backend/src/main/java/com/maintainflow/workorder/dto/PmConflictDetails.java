package com.maintainflow.workorder.dto;

import java.time.LocalDate;

/**
 * Sent with a 409 PM_CONFLICT (FR-26): the planned work order that would be put on hold,
 * so the supervisor can confirm in a dialog.
 */
public record PmConflictDetails(Long workOrderId, String equipmentCode, String equipmentName,
                                LocalDate plannedDate) {
}
