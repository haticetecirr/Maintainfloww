package com.maintainflow.workorder.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Assign or reassign a technician (FR-14, FR-15, FR-26).
 *
 * @param reason         required when the work order already has a technician (reassign)
 * @param version        the version the client last saw (NFR-12)
 * @param confirmPausePm true after the supervisor confirmed that the technician's planned
 *                       maintenance in progress may be put on hold for an urgent fault (FR-26)
 */
public record AssignRequest(@NotNull Long technicianId, @Size(max = 500) String reason,
                            @NotNull Long version, boolean confirmPausePm) {
}
