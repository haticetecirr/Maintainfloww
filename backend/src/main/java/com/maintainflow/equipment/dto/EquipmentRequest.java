package com.maintainflow.equipment.dto;

import java.time.LocalDate;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.EquipmentCategory;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/equipment and PUT /api/equipment/{eid} (FR-3).
 * The status is not part of the request: only the system sets it (FR-28).
 * When {@code nextMaintenanceDate} is empty the service calculates it (FR-22).
 */
public record EquipmentRequest(
        @NotBlank
        @Size(min = 2, max = 30)
        @Pattern(regexp = "^[A-Za-z0-9-]+$", message = "may contain only letters, digits and '-'")
        String code,

        @NotBlank
        @Size(min = 2, max = 100)
        String name,

        @NotNull
        EquipmentCategory category,

        @NotBlank
        @Size(max = 100)
        String location,

        @Size(max = 60)
        String brand,

        @Size(max = 60)
        String model,

        @Size(max = 60)
        String serialNumber,

        @NotNull
        Criticality criticality,

        @NotNull
        @Positive
        @Max(3650)
        Integer maintenanceIntervalDays,

        LocalDate lastMaintenanceDate,

        LocalDate nextMaintenanceDate) {
}
