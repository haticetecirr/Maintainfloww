package com.maintainflow.audit;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.audit.dto.AuditLogResponse;
import com.maintainflow.common.exception.NotFoundException;
import com.maintainflow.workorder.WorkOrderRepository;

/** Reads the audit history of a work order (UC-15, FR-32). There is no write method: see the listener. */
@Service
@Transactional(readOnly = true)
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final WorkOrderRepository workOrderRepository;

    public AuditLogService(AuditLogRepository auditLogRepository, WorkOrderRepository workOrderRepository) {
        this.auditLogRepository = auditLogRepository;
        this.workOrderRepository = workOrderRepository;
    }

    public List<AuditLogResponse> history(Long workOrderId) {
        if (!workOrderRepository.existsById(workOrderId)) {
            throw new NotFoundException("Work order", workOrderId);
        }
        return auditLogRepository.findByWorkOrderIdOrderByTimestampAscIdAsc(workOrderId).stream()
                .map(AuditLogResponse::from)
                .toList();
    }
}
