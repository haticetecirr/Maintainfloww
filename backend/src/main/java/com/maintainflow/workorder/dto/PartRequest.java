package com.maintainflow.workorder.dto;

import java.math.BigDecimal;

import com.maintainflow.workorder.PartUsage;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** One spare part used on a work order: name, code, quantity and unit (FR-20). */
public record PartRequest(@NotBlank @Size(max = 100) String name, @Size(max = 50) String code,
                          @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal quantity,
                          @NotBlank @Size(max = 20) String unit) {

    public PartUsage toPartUsage() {
        String trimmedCode = code == null || code.isBlank() ? null : code.trim();
        return new PartUsage(name.trim(), trimmedCode, quantity, unit.trim());
    }
}
