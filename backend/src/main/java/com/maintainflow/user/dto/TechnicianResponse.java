package com.maintainflow.user.dto;

import com.maintainflow.user.Specialty;

/**
 * A technician on the assignment screen with their specialty and open workload (FR-14).
 */
public record TechnicianResponse(Long id, String fullName, Specialty specialty, long openWorkOrderCount) {
}
