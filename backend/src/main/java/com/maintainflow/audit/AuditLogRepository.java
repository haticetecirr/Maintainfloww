package com.maintainflow.audit;

import java.util.List;

import org.springframework.data.repository.Repository;

/**
 * FR-33: the audit log can only be written and read. This interface extends Spring Data's empty
 * {@link Repository} instead of {@code JpaRepository}, so there is no update or delete method
 * that any code could call (SDD Section 7, "Audit integrity").
 */
public interface AuditLogRepository extends Repository<AuditLog, Long> {

    AuditLog save(AuditLog log);

    /** History of one work order, oldest first (FR-32). */
    List<AuditLog> findByWorkOrderIdOrderByTimestampAscIdAsc(Long workOrderId);

    long countByWorkOrderId(Long workOrderId);
}
