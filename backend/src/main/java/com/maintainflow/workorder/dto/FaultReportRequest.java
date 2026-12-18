package com.maintainflow.workorder.dto;

import com.maintainflow.workorder.ProductionImpact;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Form fields of a fault report (FR-7). Sent as multipart form data together with the
 * optional photo (FR-8). Reporter and report time are set by the system.
 */
public record FaultReportRequest(
        @NotNull Long equipmentId,
        @NotBlank @Size(min = 3, max = 120) String title,
        @NotBlank @Size(max = 2000) String description,
        @NotNull ProductionImpact impact,
        Boolean safetyRisk) {

    /** The safety risk flag is a Yes/No choice; a missing value means No. */
    public boolean hasSafetyRisk() {
        return Boolean.TRUE.equals(safetyRisk);
    }
}
