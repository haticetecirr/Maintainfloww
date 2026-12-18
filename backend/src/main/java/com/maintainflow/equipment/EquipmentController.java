package com.maintainflow.equipment;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.maintainflow.equipment.dto.EquipmentDetailResponse;
import com.maintainflow.equipment.dto.EquipmentRequest;
import com.maintainflow.equipment.dto.EquipmentResponse;

import jakarta.validation.Valid;

/**
 * Equipment register endpoints (UC-3, UC-4). Every logged-in user can view equipment;
 * only supervisors can create, edit or deactivate it (SRS Section 4).
 * There is no DELETE endpoint (FR-4, NFR-11) and no endpoint to set the status (FR-28).
 */
@RestController
@RequestMapping("/api/equipment")
public class EquipmentController {

    private final EquipmentService equipmentService;

    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    /** GET /api/equipment?q=&category=&status=&active= (FR-6). */
    @GetMapping
    public List<EquipmentResponse> search(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) EquipmentCategory category,
                                          @RequestParam(required = false) EquipmentStatus status,
                                          @RequestParam(required = false) Boolean active) {
        return equipmentService.search(q, category, status, active);
    }

    /** Repeated-failure equipment (FR-31), used by the dashboard (FR-30). */
    @GetMapping("/repeated-failures")
    public List<EquipmentResponse> repeatedFailures() {
        return equipmentService.findRepeatedFailures();
    }

    /** Detail page with status, open work orders and history (FR-5). */
    @GetMapping("/{eid}")
    public EquipmentDetailResponse detail(@PathVariable Long eid) {
        return equipmentService.getDetail(eid);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPERVISOR')")
    public EquipmentResponse create(@Valid @RequestBody EquipmentRequest request) {
        return equipmentService.create(request);
    }

    @PutMapping("/{eid}")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public EquipmentResponse update(@PathVariable Long eid, @Valid @RequestBody EquipmentRequest request) {
        return equipmentService.update(eid, request);
    }

    @PatchMapping("/{eid}/deactivate")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public EquipmentResponse deactivate(@PathVariable Long eid) {
        return equipmentService.deactivate(eid);
    }
}
