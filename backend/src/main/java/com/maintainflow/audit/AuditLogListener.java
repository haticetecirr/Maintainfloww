package com.maintainflow.audit;

import java.time.LocalDateTime;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;

/**
 * Observer (SDD Section 5.2): writes one audit record for every work order event (FR-32):
 * creation, status change, priority change, assignment, reassignment, reopen and planned date
 * change. "Target date passed" is only a notification, not a change, so it is not recorded.
 * <p>
 * {@code @EventListener} runs in the publisher's transaction, so a change is never saved
 * without its audit record.
 */
@Component
public class AuditLogListener {

    private final AuditLogRepository auditLogRepository;

    public AuditLogListener(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @EventListener
    public void on(WorkOrderEvent event) {
        if (event.type() == WorkOrderEventType.TARGET_DATE_PASSED) {
            return;
        }
        auditLogRepository.save(AuditLog.from(event, LocalDateTime.now()));
    }
}
