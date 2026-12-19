package com.maintainflow.notification;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Data access for notifications. It extends the empty {@link Repository}, so there is no delete
 * method: notifications are only created and marked as read.
 */
public interface NotificationRepository extends Repository<Notification, Long> {

    Notification save(Notification notification);

    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

    /** The user's own notifications, newest first. */
    List<Notification> findByRecipientIdOrderByCreatedAtDescIdDesc(Long recipientId, Pageable page);

    long countByRecipientIdAndReadFalse(Long recipientId);

    /** All notifications about a work order (used by the tests). */
    List<Notification> findByWorkOrderIdOrderByIdAsc(Long workOrderId);

    @Modifying
    @Query("update Notification n set n.read = true where n.recipient.id = :recipientId and n.read = false")
    int markAllRead(@Param("recipientId") Long recipientId);
}
