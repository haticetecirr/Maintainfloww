package com.maintainflow.maintenance;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.maintainflow.maintenance.dto.PlannedDateRequest;
import com.maintainflow.maintenance.dto.PostponedMaintenanceItem;
import com.maintainflow.workorder.dto.WorkOrderSummary;

import jakarta.validation.Valid;

/**
 * Postponed maintenance (FR-27, SDD Section 2.6): the list for every role and the new planned date
 * for the supervisor. New planned work orders are listed and assigned with the work order
 * endpoints ({@code GET /api/work-orders?type=PLANNED&status=OPEN}, {@code POST /{id}/assign}).
 */
@RestController
@RequestMapping("/api/work-orders")
public class PlannedMaintenanceController {

    private final PlannedMaintenanceService maintenanceService;

    public PlannedMaintenanceController(PlannedMaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @GetMapping("/postponed")
    public List<PostponedMaintenanceItem> postponed() {
        return maintenanceService.postponed(LocalDate.now());
    }

    @PutMapping("/{id}/planned-date")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public WorkOrderSummary changePlannedDate(@PathVariable Long id, @Valid @RequestBody PlannedDateRequest request) {
        return maintenanceService.changePlannedDate(id, request, LocalDate.now());
    }
}
