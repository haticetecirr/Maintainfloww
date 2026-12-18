package com.maintainflow.dashboard.dto;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;

/** Short equipment row of the dashboard. */
public record EquipmentItem(Long id, String code, String name, String location, Criticality criticality) {

    public static EquipmentItem from(Equipment e) {
        return new EquipmentItem(e.getId(), e.getCode(), e.getName(), e.getLocation(), e.getCriticality());
    }
}
