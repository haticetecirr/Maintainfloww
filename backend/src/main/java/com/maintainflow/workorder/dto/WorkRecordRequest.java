package com.maintainflow.workorder.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The technician's work record (FR-20). Every field may be empty while the work is going on
 * (draft); the completion rule of FR-21 is checked only when the work order is completed.
 *
 * @param parts   replaces the parts list of the work order; {@code null} means no parts
 * @param version the version the client last saw (NFR-12)
 */
public record WorkRecordRequest(@Size(max = 4000) String findings, @Size(max = 4000) String actionsTaken,
                                @Size(max = 4000) String completionNote, boolean noPartsUsed,
                                @Size(max = 50) List<@Valid PartRequest> parts, @NotNull Long version) {

    public List<PartRequest> partsOrEmpty() {
        return parts == null ? List.of() : parts;
    }
}
