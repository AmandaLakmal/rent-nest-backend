package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.NotificationStatus;
import com.rentnest.rentnest.entity.enums.NotificationType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One email to one user. Saved together with the change it is about, and sent afterwards by a job. */
@Getter
@Entity
@Table(name = "notifications")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification extends CompanyEntity {
    private static final int MAX_ATTEMPTS = 5;

    private Long userId;
    @Enumerated(EnumType.STRING)
    private NotificationType type;
    private Long referenceId;
    private Instant scheduledFor;
    @Enumerated(EnumType.STRING)
    private NotificationStatus status = NotificationStatus.PENDING;
    private int attempts;
    private Instant nextTryAt;
    private Instant sentAt;

    public Notification(Long companyId, Long userId, NotificationType type, Long referenceId, Instant scheduledFor) {
        super(companyId);
        this.userId = userId;
        this.type = type;
        this.referenceId = referenceId;
        this.scheduledFor = scheduledFor;
        this.nextTryAt = scheduledFor;
    }

    public void sent(Instant now) {
        status = NotificationStatus.SENT;
        sentAt = now;
    }

    public void skip() {
        status = NotificationStatus.SKIPPED;
    }

    /** Waits longer after each failure: 5, 20, 45 and 80 minutes. */
    public void failed(Instant now) {
        attempts++;
        nextTryAt = now.plusSeconds(300L * attempts * attempts);
        if (attempts >= MAX_ATTEMPTS) {
            status = NotificationStatus.FAILED;
        }
    }
}
