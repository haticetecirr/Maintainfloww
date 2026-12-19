package com.maintainflow.notification;

import java.time.LocalDateTime;

import com.maintainflow.user.User;
import com.maintainflow.workorder.WorkOrder;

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
 * An in-app notification for one user about one work order (FR-29, SDD Section 4).
 * Notifications are never deleted; the user only marks them as read.
 */
@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notification_recipient_read",
        columnList = "recipient_id, is_read"))
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false, updatable = false)
    private User recipient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_order_id", nullable = false, updatable = false)
    private WorkOrder workOrder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private NotificationType type;

    /** Short English description for API clients and logs; the screen shows a Turkish text by type. */
    @Column(nullable = false, length = 300, updatable = false)
    private String message;

    /** Highlighted in the list: an Urgent work order (FR-29). */
    @Column(nullable = false, updatable = false)
    private boolean urgent;

    /** "read" is a reserved word in some databases, so the column is called is_read. */
    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected Notification() {
        // for JPA
    }

    public Notification(User recipient, WorkOrder workOrder, NotificationType type, String message,
                        boolean urgent, LocalDateTime createdAt) {
        this.recipient = recipient;
        this.workOrder = workOrder;
        this.type = type;
        this.message = message;
        this.urgent = urgent;
        this.createdAt = createdAt;
    }

    public void markRead() {
        this.read = true;
    }

    public Long getId() {
        return id;
    }

    public User getRecipient() {
        return recipient;
    }

    public WorkOrder getWorkOrder() {
        return workOrder;
    }

    public NotificationType getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public boolean isUrgent() {
        return urgent;
    }

    public boolean isRead() {
        return read;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
