package com.maintainflow.workorder.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Reject a wrong or duplicate report; the reason is mandatory (FR-16). */
public record RejectRequest(@Size(max = 500) String reason, @NotNull Long version) {
}
