package com.maintainflow.equipment.dto;

import java.time.LocalDate;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.equipment.EquipmentStatus;

/**
 * One equipment in the list and on the detail page.
 * {@code faultCount90Days} and {@code repeatedFailure} come from FR-31.
 */
public record EquipmentResponse(Long id, String code, String name, EquipmentCategory category, String location,
                                String brand, String model, String serialNumber, Criticality criticality,
                                int maintenanceIntervalDays, LocalDate lastMaintenanceDate,
                                LocalDate nextMaintenanceDate, EquipmentStatus status, boolean active,
                                long faultCount90Days, boolean repeatedFailure) {

    public static EquipmentResponse from(Equipment e, long faultCount90Days, boolean repeatedFailure) {
        return new EquipmentResponse(e.getId(), e.getCode(), e.getName(), e.getCategory(), e.getLocation(),
                e.getBrand(), e.getModel(), e.getSerialNumber(), e.getCriticality(),
                e.getMaintenanceIntervalDays(), e.getLastMaintenanceDate(), e.getNextMaintenanceDate(),
                e.getStatus(), e.isActive(), faultCount90Days, repeatedFailure);
    }
}
