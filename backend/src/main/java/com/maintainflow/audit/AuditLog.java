package com.maintainflow.audit;

import java.time.LocalDateTime;

import org.hibernate.annotations.Immutable;

import com.maintainflow.user.User;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One line of the audit log of a work order (FR-32): who changed what, when, from which value to
 * which value and why. Records are append-only (FR-33): the class has no setters, Hibernate never
 * updates it ({@link Immutable}) and {@link AuditLogRepository} offers no update or delete.
 */
@Entity
@Immutable
@Table(name = "audit_logs", indexes = @Index(name = "idx_audit_work_order", columnList = "work_order_id"))
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_order_id", nullable = false, updatable = false)
    private WorkOrder workOrder;

    /** The user who made the change; {@code null} when the system (scheduler) made it. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", updatable = false)
    private User changedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private WorkOrderEventType action;

    @Column(nullable = false, updatable = false)
    private LocalDateTime timestamp;

    @Column(name = "old_value", length = 200, updatable = false)
    private String oldValue;

    @Column(name = "new_value", length = 200, updatable = false)
    private String newValue;

    @Column(length = 500, updatable = false)
    private String reason;

    protected AuditLog() {
        // for JPA
    }

    public AuditLog(WorkOrder workOrder, User changedBy, WorkOrderEventType action, LocalDateTime timestamp,
                    String oldValue, String newValue, String reason) {
        this.workOrder = workOrder;
        this.changedBy = changedBy;
        this.action = action;
        this.timestamp = timestamp;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.reason = reason;
    }

    /** Builds the record of an event. Users are stored by full name, statuses and priorities by name. */
    public static AuditLog from(WorkOrderEvent event, LocalDateTime timestamp) {
        return new AuditLog(event.workOrder(), event.actor(), event.type(), timestamp,
                text(event.oldValue()), text(event.newValue()), event.reason());
    }

    /** Turns an event value into the text that is stored: a user's full name, an enum name or toString. */
    static String text(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof User user) {
            return user.getFullName();
        }
        if (value instanceof Enum<?> e) {
            return e.name();
        }
        return value.toString();
    }

    public Long getId() {
        return id;
    }

    public WorkOrder getWorkOrder() {
        return workOrder;
    }

    public User getChangedBy() {
        return changedBy;
    }

    public WorkOrderEventType getAction() {
        return action;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getOldValue() {
        return oldValue;
    }

    public String getNewValue() {
        return newValue;
    }

    public String getReason() {
        return reason;
    }
}
