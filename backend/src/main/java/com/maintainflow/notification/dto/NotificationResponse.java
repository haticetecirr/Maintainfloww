package com.maintainflow.notification.dto;

import java.time.LocalDateTime;

import org.hibernate.Hibernate;

import com.maintainflow.notification.Notification;
import com.maintainflow.notification.NotificationType;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderType;

/** One notification in the list (FR-29). {@code title} is {@code null} for planned work orders. */
public record NotificationResponse(Long id, NotificationType type, String message, boolean urgent, boolean read,
                                   LocalDateTime createdAt, Long workOrderId, WorkOrderType workOrderType,
                                   String title, Priority priority, String equipmentCode, String equipmentName) {

    public static NotificationResponse from(Notification n) {
        // The work order is a lazy proxy; unproxy it so the fault fields can be read.
        WorkOrder wo = (WorkOrder) Hibernate.unproxy(n.getWorkOrder());
        String title = wo instanceof FaultWorkOrder fault ? fault.getTitle() : null;
        return new NotificationResponse(n.getId(), n.getType(), n.getMessage(), n.isUrgent(), n.isRead(),
                n.getCreatedAt(), wo.getId(), wo.getType(), title, wo.getPriority(),
                wo.getEquipment().getCode(), wo.getEquipment().getName());
    }
}
