package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.Notification;
import com.rentnest.rentnest.entity.enums.NotificationType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    boolean existsByUserIdAndTypeAndReferenceIdAndScheduledFor(Long userId, NotificationType type, Long referenceId,
            Instant scheduledFor);

    /** Scheduled job only: it has no logged-in user, so it covers every company. */
    @Query("select n.id from Notification n where n.status = NotificationStatus.PENDING and n.nextTryAt <= :now"
            + " and n.type in :types order by n.nextTryAt, n.id")
    List<Long> findDue(Instant now, Collection<NotificationType> types, Pageable limit);
}
