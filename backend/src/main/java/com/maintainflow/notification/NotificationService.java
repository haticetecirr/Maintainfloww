package com.maintainflow.notification;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.common.exception.NotFoundException;
import com.maintainflow.notification.dto.NotificationResponse;
import com.maintainflow.security.CurrentUser;

/**
 * Reads and marks the current user's own notifications (UC-13, FR-29). A user never sees or
 * changes another user's notifications: every query is filtered by the logged-in user's id.
 * Notifications are created only by {@link NotificationListener}.
 */
@Service
@Transactional
public class NotificationService {

    /** The list shows the newest notifications only. */
    public static final int LIST_LIMIT = 50;

    private final NotificationRepository notificationRepository;
    private final CurrentUser currentUser;

    public NotificationService(NotificationRepository notificationRepository, CurrentUser currentUser) {
        this.notificationRepository = notificationRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list() {
        return notificationRepository
                .findByRecipientIdOrderByCreatedAtDescIdDesc(currentUser.id(), PageRequest.of(0, LIST_LIMIT)).stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return notificationRepository.countByRecipientIdAndReadFalse(currentUser.id());
    }

    /** Someone else's notification is answered with 404, so its existence is not revealed. */
    public NotificationResponse markRead(Long id) {
        Notification n = notificationRepository.findByIdAndRecipientId(id, currentUser.id())
                .orElseThrow(() -> new NotFoundException("Notification", id));
        n.markRead();
        return NotificationResponse.from(n);
    }

    public int markAllRead() {
        return notificationRepository.markAllRead(currentUser.id());
    }
}
