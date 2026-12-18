package com.maintainflow.workorder.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of the lifecycle actions (start, hold, resume, complete, close, send back, reopen).
 *
 * @param reason  required for hold, send back and reopen (FR-17, FR-18); ignored by the others
 * @param version the version the client last saw (NFR-12)
 */
public record StatusChangeRequest(@Size(max = 500) String reason, @NotNull Long version) {
}
