package com.maintainflow.notification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.user.UserRepository;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.event.WorkOrderEvent;

/**
 * Observer (SDD Section 5.2): decides who is notified about a work order event, following the
 * table of FR-29, and saves one {@link Notification} per person. The work order services and the
 * scheduler only publish the event; they do not know this listener.
 * <ul>
 *   <li>New fault reported → supervisors (Urgent ones highlighted)</li>
 *   <li>Planned work order created by the daily job → supervisors</li>
 *   <li>Assigned → that technician; reassigned → previous and new technician</li>
 *   <li>Priority changed → the assigned technician</li>
 *   <li>Completed → supervisors; closed or rejected → the reporting operator</li>
 *   <li>Reopened → the assigned technician</li>
 *   <li>Target date passed → the assigned technician and the supervisors</li>
 * </ul>
 * Nobody is notified about their own action, and inactive users get nothing. Technicians are
 * only ever notified about work orders assigned to them (FR-29).
 * It runs in the publisher's transaction, so a notification exists only if the change was saved.
 */
@Component
public class NotificationListener {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationListener(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @EventListener
    public void on(WorkOrderEvent event) {
        WorkOrder wo = event.workOrder();
        // LinkedHashMap by user id: each person gets at most one notification per event.
        Map<Long, Recipient> recipients = new LinkedHashMap<>();

        switch (event.type()) {
            case CREATED -> addSupervisors(recipients, wo instanceof FaultWorkOrder
                    ? NotificationType.NEW_FAULT : NotificationType.PM_CREATED);
            case ASSIGNED -> add(recipients, asUser(event.newValue()), NotificationType.ASSIGNED);
            case REASSIGNED -> {
                add(recipients, asUser(event.oldValue()), NotificationType.UNASSIGNED);
                add(recipients, asUser(event.newValue()), NotificationType.ASSIGNED);
            }
            case PRIORITY_CHANGED -> add(recipients, wo.getAssignedTechnician(), NotificationType.PRIORITY_CHANGED);
            case STATUS_CHANGED -> {
                if (event.newValue() == WorkOrderStatus.COMPLETED) {
                    addSupervisors(recipients, NotificationType.COMPLETED);
                } else if (event.newValue() == WorkOrderStatus.CLOSED) {
                    add(recipients, reporterOf(wo), NotificationType.CLOSED);
                } else if (event.newValue() == WorkOrderStatus.REJECTED) {
                    add(recipients, reporterOf(wo), NotificationType.REJECTED);
                }
            }
            case REOPENED -> add(recipients, wo.getAssignedTechnician(), NotificationType.REOPENED);
            case TARGET_DATE_PASSED -> {
                add(recipients, wo.getAssignedTechnician(), NotificationType.TARGET_DATE_PASSED);
                addSupervisors(recipients, NotificationType.TARGET_DATE_PASSED);
            }
            default -> {
                // PLANNED_DATE_CHANGED is only written to the audit log.
            }
        }

        User actor = event.actor();
        boolean urgent = wo.getPriority() == Priority.URGENT;
        LocalDateTime now = LocalDateTime.now();
        for (Recipient r : recipients.values()) {
            if (!r.user().isActive() || (actor != null && Objects.equals(actor.getId(), r.user().getId()))) {
                continue;
            }
            notificationRepository.save(new Notification(r.user(), wo, r.type(), message(r.type(), wo), urgent, now));
        }
    }

    private record Recipient(User user, NotificationType type) {
    }

    private static void add(Map<Long, Recipient> recipients, User user, NotificationType type) {
        if (user != null) {
            recipients.putIfAbsent(user.getId(), new Recipient(user, type));
        }
    }

    private void addSupervisors(Map<Long, Recipient> recipients, NotificationType type) {
        for (User supervisor : userRepository.findByRoleAndActiveTrueOrderByFullNameAsc(Role.SUPERVISOR)) {
            add(recipients, supervisor, type);
        }
    }

    private static User asUser(Object value) {
        return value instanceof User user ? user : null;
    }

    private static User reporterOf(WorkOrder wo) {
        return wo instanceof FaultWorkOrder fault ? fault.getReporter() : null;
    }

    /** English text stored with the notification; the screen builds its Turkish text from the type. */
    static String message(NotificationType type, WorkOrder wo) {
        String subject = "Work order #" + wo.getId() + " (" + wo.getEquipment().getCode() + ")";
        List<String> parts = new ArrayList<>();
        parts.add(subject);
        parts.add(switch (type) {
            case NEW_FAULT -> "new fault reported";
            case PM_CREATED -> "planned maintenance created";
            case ASSIGNED -> "assigned to you";
            case UNASSIGNED -> "reassigned to another technician";
            case PRIORITY_CHANGED -> "priority changed to " + wo.getPriority();
            case COMPLETED -> "completed, waiting for your check";
            case CLOSED -> "closed";
            case REJECTED -> "rejected";
            case REOPENED -> "reopened";
            case TARGET_DATE_PASSED -> "target date passed";
        });
        return String.join(": ", parts);
    }
}
