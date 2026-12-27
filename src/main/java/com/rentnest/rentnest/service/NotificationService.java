package com.rentnest.rentnest.service;

import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.enums.NotificationType;
import java.time.Instant;
import java.time.LocalDate;

/** Saves emails to send. Sending happens later, so a mail problem never undoes the change itself. */
public interface NotificationService {
    /** Call it inside the transaction that makes the change. */
    void tell(Long companyId, Long userId, NotificationType type, Long referenceId);

    /** Tells the landlord and the managers of the property, except the user who made the change. */
    void tellStaff(Property property, NotificationType type, Long referenceId, Long exceptUserId);

    /** Plans rent reminders and lease warnings. Running it twice is safe. */
    void planReminders(LocalDate today);

    /** Sends what is due. */
    void sendDue(Instant now);
}
