package com.maintainflow.workorder;

import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.maintainflow.file.PhotoStorageService;
import com.maintainflow.workorder.dto.AssignRequest;
import com.maintainflow.workorder.dto.CommentRequest;
import com.maintainflow.workorder.dto.CommentResponse;
import com.maintainflow.workorder.dto.FaultReportRequest;
import com.maintainflow.workorder.dto.PriorityChangeRequest;
import com.maintainflow.workorder.dto.RejectRequest;
import com.maintainflow.workorder.dto.WorkOrderDetailResponse;
import com.maintainflow.workorder.dto.WorkOrderSummary;

import jakarta.validation.Valid;

/**
 * Work order endpoints of module 3 (SDD Section 2.6): fault reporting (UC-5), own reports (UC-6),
 * review, priority and assignment (UC-7, UC-8). Module 4 adds the lifecycle actions here.
 * There is no DELETE endpoint: reports are rejected, never deleted (FR-16, NFR-11).
 */
@RestController
@RequestMapping("/api/work-orders")
public class WorkOrderController {

    private final WorkOrderService workOrderService;

    public WorkOrderController(WorkOrderService workOrderService) {
        this.workOrderService = workOrderService;
    }

    /** Report a fault: form fields plus an optional photo, as multipart/form-data (FR-7, FR-8). */
    @PostMapping(path = "/faults", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public WorkOrderSummary reportFault(@Valid @ModelAttribute FaultReportRequest report,
                                        @RequestPart(name = "photo", required = false) MultipartFile photo) {
        return workOrderService.reportFault(report, photo);
    }

    /**
     * GET /api/work-orders?equipmentId=&type=&status=OPEN,ASSIGNED&active=&mine=
     * Used for open faults on a machine (FR-9), my reports (FR-10) and the review queue (FR-11).
     */
    @GetMapping
    public List<WorkOrderSummary> list(@RequestParam(required = false) Long equipmentId,
                                       @RequestParam(required = false) WorkOrderType type,
                                       @RequestParam(required = false) List<WorkOrderStatus> status,
                                       @RequestParam(required = false) Boolean active,
                                       @RequestParam(defaultValue = "false") boolean mine) {
        return workOrderService.list(equipmentId, type, status, active, mine);
    }

    @GetMapping("/{id}")
    public WorkOrderDetailResponse detail(@PathVariable Long id) {
        return workOrderService.getDetail(id);
    }

    /** The photo of a fault report; only for logged-in users (NFR-5). */
    @GetMapping("/{id}/photo")
    public ResponseEntity<Resource> photo(@PathVariable Long id) {
        Resource photo = workOrderService.getPhoto(id);
        return ResponseEntity.ok()
                .contentType(PhotoStorageService.mediaTypeOf(photo.getFilename()))
                .cacheControl(CacheControl.noStore())
                .body(photo);
    }

    /** Comment on a fault report: the reporting operator or a supervisor (FR-10). */
    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPERATOR','SUPERVISOR')")
    public CommentResponse addComment(@PathVariable Long id, @Valid @RequestBody CommentRequest request) {
        return workOrderService.addComment(id, request.text());
    }

    /** Assign or reassign a technician (FR-14, FR-15, FR-26). */
    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public WorkOrderSummary assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        return workOrderService.assign(id, request);
    }

    /** Accept or change the suggested priority (FR-12, FR-13, FR-15). */
    @PutMapping("/{id}/priority")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public WorkOrderSummary changePriority(@PathVariable Long id, @Valid @RequestBody PriorityChangeRequest request) {
        return workOrderService.changePriority(id, request);
    }

    /** Reject a wrong or duplicate report with a reason (FR-16). */
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public WorkOrderSummary reject(@PathVariable Long id, @Valid @RequestBody RejectRequest request) {
        return workOrderService.reject(id, request);
    }
}
