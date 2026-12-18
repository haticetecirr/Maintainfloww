package com.maintainflow.audit;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.maintainflow.audit.dto.AuditLogResponse;

/**
 * GET /api/work-orders/{id}/history: the audit history of a work order for every role (UC-15, FR-32).
 * Only GET exists: the audit log cannot be edited or deleted through the API (FR-33).
 */
@RestController
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping("/api/work-orders/{id}/history")
    public List<AuditLogResponse> history(@PathVariable Long id) {
        return auditLogService.history(id);
    }
}
