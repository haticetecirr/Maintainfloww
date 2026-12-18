package com.maintainflow.audit.dto;

import java.time.LocalDateTime;

import com.maintainflow.audit.AuditLog;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.workorder.event.WorkOrderEventType;

/**
 * One line of the work order history (FR-32). {@code userName} is {@code null} for changes made
 * by the system. Status and priority values are sent as names (e.g. IN_PROGRESS) so the client can
 * translate them; technicians are sent by full name.
 */
public record AuditLogResponse(Long id, WorkOrderEventType action, LocalDateTime timestamp, Long userId,
                               String userName, Role userRole, String oldValue, String newValue, String reason) {

    public static AuditLogResponse from(AuditLog log) {
        User user = log.getChangedBy();
        return new AuditLogResponse(log.getId(), log.getAction(), log.getTimestamp(),
                user == null ? null : user.getId(), user == null ? null : user.getFullName(),
                user == null ? null : user.getRole(), log.getOldValue(), log.getNewValue(), log.getReason());
    }
}
