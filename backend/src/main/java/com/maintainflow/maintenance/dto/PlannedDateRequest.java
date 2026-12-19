package com.maintainflow.maintenance.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of PUT /api/work-orders/{id}/planned-date: the supervisor sets a new date for a postponed
 * planned work order (FR-27).
 *
 * @param plannedDate the new date, today or later
 * @param reason      optional note, stored in the audit log
 * @param version     the version the client last saw (NFR-12)
 */
public record PlannedDateRequest(@NotNull LocalDate plannedDate, @Size(max = 500) String reason,
                                 @NotNull Long version) {
}
