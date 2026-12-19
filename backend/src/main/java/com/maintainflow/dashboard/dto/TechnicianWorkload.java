package com.maintainflow.dashboard.dto;

import com.maintainflow.user.Specialty;

/** Number of open work orders (Assigned, In Progress, On Hold) of one technician (FR-30). */
public record TechnicianWorkload(Long technicianId, String fullName, Specialty specialty, long openWorkOrders) {
}
