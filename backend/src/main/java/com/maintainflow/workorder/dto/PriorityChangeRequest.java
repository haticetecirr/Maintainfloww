package com.maintainflow.workorder.dto;

import com.maintainflow.workorder.Priority;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Change the priority (FR-12, FR-15). The reason is required once the work order is assigned;
 * during the first review of an Open report the supervisor may simply change the suggestion.
 */
public record PriorityChangeRequest(@NotNull Priority priority, @Size(max = 500) String reason,
                                    @NotNull Long version) {
}
