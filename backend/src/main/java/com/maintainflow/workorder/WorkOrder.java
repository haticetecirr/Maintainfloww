package com.maintainflow.workorder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.user.User;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * A unit of maintenance work. Fault and planned work orders are stored in one table
 * (single-table inheritance, SDD Section 2.5) and share one status model.
 * Work orders are never deleted; they end as Closed or Rejected (FR-16, NFR-11).
 */
@Entity
@Table(name = "work_orders", indexes = {
        @Index(name = "idx_wo_equipment_status", columnList = "equipment_id, status"),
        @Index(name = "idx_wo_technician_status", columnList = "assigned_technician_id, status")
})
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "type", discriminatorType = DiscriminatorType.STRING, length = 10)
public abstract class WorkOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkOrderStatus status = WorkOrderStatus.OPEN;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Priority priority;

    @Column(name = "target_date")
    private LocalDateTime targetDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_technician_id")
    private User assignedTechnician;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "reopen_count", nullable = false)
    private int reopenCount;

    // Work record (FR-20). Each work order has exactly one work record, so it is stored here.
    @Column(columnDefinition = "TEXT")
    private String findings;

    @Column(name = "actions_taken", columnDefinition = "TEXT")
    private String actionsTaken;

    @Column(name = "completion_note", columnDefinition = "TEXT")
    private String completionNote;

    @Column(name = "no_parts_used", nullable = false)
    private boolean noPartsUsed;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    /** Set once the "target date passed" notification is sent, so it is sent only once. */
    @Column(name = "overdue_notified", nullable = false)
    private boolean overdueNotified;

    /** Optimistic locking (NFR-12): a stale update is refused instead of overwriting. */
    @Version
    @Column(nullable = false)
    private long version;

    @OneToMany(mappedBy = "workOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<PartUsage> parts = new ArrayList<>();

    @OneToMany(mappedBy = "workOrder", cascade = CascadeType.ALL)
    @OrderBy("createdAt ASC")
    private List<Comment> comments = new ArrayList<>();

    protected WorkOrder() {
        // for JPA
    }

    protected WorkOrder(Equipment equipment) {
        this.equipment = equipment;
    }

    /** FAULT or PLANNED; implemented by each subclass. */
    public abstract WorkOrderType getType();

    /** True unless the work order is Closed or Rejected (FR-28). */
    public boolean isActive() {
        return !status.isFinal();
    }

    /** True when work is still pending and the target date has passed (FR-24). */
    public boolean isOverdue(LocalDateTime now) {
        return status.isPending() && targetDate != null && targetDate.isBefore(now);
    }

    /**
     * FR-21: a work order can be completed only when findings, actions taken and a completion note
     * are filled, and at least one part is listed or "No parts used" is selected.
     */
    public void requireCompletionFields() {
        requireText("findings", findings);
        requireText("actionsTaken", actionsTaken);
        requireText("completionNote", completionNote);
        if (parts.isEmpty() && !noPartsUsed) {
            throw new ValidationException("parts", "PartsRequired",
                    "List at least one part or select \"No parts used\"");
        }
    }

    private static void requireText(String field, String value) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(field, "NotBlank", "This field is required to complete the work order");
        }
    }

    /**
     * FR-20: saves the technician's work record. The parts list is replaced by the given one.
     * Listing parts and selecting "No parts used" at the same time is refused.
     */
    public void updateWorkRecord(String findings, String actionsTaken, String completionNote,
                                 boolean noPartsUsed, List<PartUsage> newParts) {
        if (noPartsUsed && !newParts.isEmpty()) {
            throw new ValidationException("parts", "PartsConflict",
                    "Parts cannot be listed when \"No parts used\" is selected");
        }
        this.findings = trimToNull(findings);
        this.actionsTaken = trimToNull(actionsTaken);
        this.completionNote = trimToNull(completionNote);
        this.noPartsUsed = noPartsUsed;
        parts.clear();
        newParts.forEach(this::addPart);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public void addPart(PartUsage part) {
        part.setWorkOrder(this);
        parts.add(part);
    }

    public void addComment(Comment comment) {
        comment.setWorkOrder(this);
        comments.add(comment);
    }

    public Long getId() {
        return id;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public WorkOrderStatus getStatus() {
        return status;
    }

    /** Changed only by the work order state classes (State pattern, SDD Section 5.1). */
    public void setStatus(WorkOrderStatus status) {
        this.status = status;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public LocalDateTime getTargetDate() {
        return targetDate;
    }

    public void setTargetDate(LocalDateTime targetDate) {
        this.targetDate = targetDate;
    }

    public User getAssignedTechnician() {
        return assignedTechnician;
    }

    public void setAssignedTechnician(User assignedTechnician) {
        this.assignedTechnician = assignedTechnician;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public int getReopenCount() {
        return reopenCount;
    }

    public void incrementReopenCount() {
        this.reopenCount++;
    }

    public String getFindings() {
        return findings;
    }

    public void setFindings(String findings) {
        this.findings = findings;
    }

    public String getActionsTaken() {
        return actionsTaken;
    }

    public void setActionsTaken(String actionsTaken) {
        this.actionsTaken = actionsTaken;
    }

    public String getCompletionNote() {
        return completionNote;
    }

    public void setCompletionNote(String completionNote) {
        this.completionNote = completionNote;
    }

    public boolean isNoPartsUsed() {
        return noPartsUsed;
    }

    public void setNoPartsUsed(boolean noPartsUsed) {
        this.noPartsUsed = noPartsUsed;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(LocalDateTime closedAt) {
        this.closedAt = closedAt;
    }

    public boolean isOverdueNotified() {
        return overdueNotified;
    }

    public void setOverdueNotified(boolean overdueNotified) {
        this.overdueNotified = overdueNotified;
    }

    public long getVersion() {
        return version;
    }

    public List<PartUsage> getParts() {
        return parts;
    }

    public List<Comment> getComments() {
        return comments;
    }
}
