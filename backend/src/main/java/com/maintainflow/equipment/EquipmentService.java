package com.maintainflow.equipment;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.common.exception.NotFoundException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.equipment.dto.EquipmentDetailResponse;
import com.maintainflow.equipment.dto.EquipmentRequest;
import com.maintainflow.equipment.dto.EquipmentResponse;
import com.maintainflow.equipment.dto.WorkOrderHistoryItem;
import com.maintainflow.workorder.WorkOrder;

/**
 * Equipment register rules (FR-3 to FR-6, FR-31, NFR-11):
 * codes are unique and stored in upper case, the next maintenance date is calculated when it
 * is not given (FR-22), equipment is deactivated instead of deleted, and the status is never
 * taken from a request (FR-28).
 */
@Service
@Transactional
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;
    private final EquipmentWorkOrderRepository workOrderRepository;
    private final RepeatedFailureDetector repeatedFailureDetector;

    public EquipmentService(EquipmentRepository equipmentRepository,
                            EquipmentWorkOrderRepository workOrderRepository,
                            RepeatedFailureDetector repeatedFailureDetector) {
        this.equipmentRepository = equipmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.repeatedFailureDetector = repeatedFailureDetector;
    }

    /**
     * Search and filter (FR-6). Every parameter is optional; the list is sorted by code.
     * Fault reporting calls it with {@code active = true}, because inactive equipment is hidden
     * from new reports (FR-4).
     */
    @Transactional(readOnly = true)
    public List<EquipmentResponse> search(String text, EquipmentCategory category, EquipmentStatus status,
                                          Boolean active) {
        Specification<Equipment> spec = Specification.allOf(
                EquipmentSpecifications.codeOrNameContains(text),
                EquipmentSpecifications.hasCategory(category),
                EquipmentSpecifications.hasStatus(status),
                EquipmentSpecifications.isActive(active));
        List<Equipment> found = equipmentRepository.findAll(spec, Sort.by("code"));
        Map<Long, Long> faultCounts = faultCountsInWindow();
        return found.stream().map(e -> toResponse(e, faultCounts.getOrDefault(e.getId(), 0L))).toList();
    }

    /** Loads an equipment or throws 404. Other modules use this to resolve equipment ids. */
    @Transactional(readOnly = true)
    public Equipment getById(Long id) {
        return equipmentRepository.findById(id).orElseThrow(() -> new NotFoundException("Equipment", id));
    }

    /** Detail page (FR-5): status, open work orders and the history of finished work orders. */
    @Transactional(readOnly = true)
    public EquipmentDetailResponse getDetail(Long id) {
        Equipment equipment = getById(id);
        List<WorkOrder> all = workOrderRepository.findHistory(id);
        List<WorkOrderHistoryItem> open = all.stream().filter(WorkOrder::isActive)
                .map(WorkOrderHistoryItem::from).toList();
        List<WorkOrderHistoryItem> finished = all.stream().filter(w -> !w.isActive())
                .map(WorkOrderHistoryItem::from).toList();
        return new EquipmentDetailResponse(toResponse(equipment, countFaults(equipment)), open, finished);
    }

    /** Equipment that is currently flagged as repeated-failure (FR-31), e.g. for the dashboard (FR-30). */
    @Transactional(readOnly = true)
    public List<EquipmentResponse> findRepeatedFailures() {
        return search(null, null, null, true).stream().filter(EquipmentResponse::repeatedFailure).toList();
    }

    public EquipmentResponse create(EquipmentRequest request) {
        String code = normalizeCode(request.code());
        if (equipmentRepository.existsByCode(code)) {
            throw duplicateCode();
        }
        Equipment equipment = new Equipment(code, request.name().trim(), request.category(),
                request.location().trim(), request.criticality(), request.maintenanceIntervalDays());
        apply(equipment, request);
        return toResponse(equipmentRepository.save(equipment), 0);
    }

    public EquipmentResponse update(Long id, EquipmentRequest request) {
        Equipment equipment = getById(id);
        String code = normalizeCode(request.code());
        if (!code.equals(equipment.getCode()) && equipmentRepository.existsByCode(code)) {
            throw duplicateCode();
        }
        equipment.setCode(code);
        equipment.setName(request.name().trim());
        equipment.setCategory(request.category());
        equipment.setLocation(request.location().trim());
        equipment.setCriticality(request.criticality());
        equipment.setMaintenanceIntervalDays(request.maintenanceIntervalDays());
        apply(equipment, request);
        return toResponse(equipment, countFaults(equipment));
    }

    /**
     * Equipment is never deleted (FR-4, NFR-11). Inactive equipment keeps its history but cannot
     * be chosen for new reports. Equipment with open work orders must be finished first.
     */
    public EquipmentResponse deactivate(Long id) {
        Equipment equipment = getById(id);
        long open = workOrderRepository.findActive(id).size();
        if (open > 0) {
            throw new ValidationException(null, "EquipmentOpenWorkOrders",
                    "Equipment has " + open + " open work orders; close or reject them first");
        }
        equipment.deactivate();
        return toResponse(equipment, countFaults(equipment));
    }

    /** Codes are case-insensitive: "cnc-01" and "CNC-01" are the same machine. */
    public static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    /** Optional fields and maintenance dates (FR-3, FR-22). */
    private static void apply(Equipment equipment, EquipmentRequest request) {
        equipment.setBrand(blankToNull(request.brand()));
        equipment.setModel(blankToNull(request.model()));
        equipment.setSerialNumber(blankToNull(request.serialNumber()));

        LocalDate last = request.lastMaintenanceDate();
        LocalDate next = request.nextMaintenanceDate();
        if (last != null && last.isAfter(LocalDate.now())) {
            throw new ValidationException("lastMaintenanceDate", "FutureDate",
                    "Last maintenance date cannot be in the future");
        }
        if (next == null) {
            // FR-22: next date = last maintenance + interval; without a last date we count from today.
            next = (last != null ? last : LocalDate.now()).plusDays(request.maintenanceIntervalDays());
        } else if (last != null && !next.isAfter(last)) {
            throw new ValidationException("nextMaintenanceDate", "BeforeLast",
                    "Next maintenance date must be after the last maintenance date");
        }
        equipment.setLastMaintenanceDate(last);
        equipment.setNextMaintenanceDate(next);
    }

    private EquipmentResponse toResponse(Equipment equipment, long faultCount) {
        return EquipmentResponse.from(equipment, faultCount,
                repeatedFailureDetector.isRepeatedFailure(equipment.getCriticality(), faultCount));
    }

    private long countFaults(Equipment equipment) {
        if (equipment.getId() == null) {
            return 0;
        }
        LocalDateTime since = repeatedFailureDetector.windowStart(LocalDateTime.now());
        return workOrderRepository.countFaultsSince(equipment.getId(), since);
    }

    private Map<Long, Long> faultCountsInWindow() {
        LocalDateTime since = repeatedFailureDetector.windowStart(LocalDateTime.now());
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : workOrderRepository.countFaultsPerEquipmentSince(since)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static ValidationException duplicateCode() {
        return new ValidationException("code", "Duplicate", "Equipment code is already used");
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
