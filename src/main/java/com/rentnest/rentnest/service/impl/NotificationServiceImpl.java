package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.entity.Notification;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.PropertyManager;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.NotificationType;
import com.rentnest.rentnest.integration.mail.MailSender;
import com.rentnest.rentnest.repository.InvoiceRepository;
import com.rentnest.rentnest.repository.InvoiceRepository.DueInvoice;
import com.rentnest.rentnest.repository.LeaseRepository;
import com.rentnest.rentnest.repository.LeaseRepository.EndingLease;
import com.rentnest.rentnest.repository.NotificationRepository;
import com.rentnest.rentnest.repository.PropertyManagerRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.service.NotificationService;
import com.rentnest.rentnest.service.impl.NotificationWriter.Email;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {
    private static final int BATCH = 50;
    private static final int SOON = 3;
    /** A reminder that is this old would only confuse people. */
    private static final int LATE_WINDOW = 10;
    private static final List<Integer> WARNING_DAYS = List.of(7, 30, 60);
    private static final LocalTime DAY_STARTS = LocalTime.of(8, 0);
    private static final LocalTime DAY_ENDS = LocalTime.of(20, 0);

    private final NotificationRepository notificationRepository;
    private final InvoiceRepository invoiceRepository;
    private final LeaseRepository leaseRepository;
    private final PropertyManagerRepository managerRepository;
    private final UserRepository userRepository;
    private final NotificationWriter writer;
    private final MailSender mailSender;
    private final TransactionTemplate transaction;
    private final Clock clock;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void tell(Long companyId, Long userId, NotificationType type, Long referenceId) {
        // MySQL keeps microseconds.
        notificationRepository.save(new Notification(companyId, userId, type, referenceId,
                clock.instant().truncatedTo(ChronoUnit.MICROS)));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void tellStaff(Property property, NotificationType type, Long referenceId, Long exceptUserId) {
        Stream.concat(Stream.of(property.getLandlordId()),
                managerRepository.findByCompanyIdAndPropertyId(property.getCompanyId(), property.getId()).stream()
                        .map(PropertyManager::getUserId))
                .distinct().filter(id -> !id.equals(exceptUserId))
                .forEach(id -> tell(property.getCompanyId(), id, type, referenceId));
    }

    @Override
    public void planReminders(LocalDate today) {
        for (DueInvoice i : invoiceRepository.findDue(today.minusDays(LATE_WINDOW), today.plusDays(SOON))) {
            long days = ChronoUnit.DAYS.between(i.getDueDate(), today);
            if (days < 0) {
                plan(i.getCompanyId(), i.getTenantId(), NotificationType.RENT_DUE_SOON, i.getId(),
                        i.getDueDate().minusDays(SOON));
            } else if (days == 0) {
                plan(i.getCompanyId(), i.getTenantId(), NotificationType.RENT_DUE_TODAY, i.getId(), i.getDueDate());
            } else if (days >= SOON) {
                plan(i.getCompanyId(), i.getTenantId(), NotificationType.RENT_LATE, i.getId(),
                        i.getDueDate().plusDays(SOON));
            }
        }
        int first = WARNING_DAYS.get(WARNING_DAYS.size() - 1);
        for (EndingLease l : leaseRepository.findEnding(today, today.plusDays(first))) {
            long left = ChronoUnit.DAYS.between(today, l.getEndDate());
            WARNING_DAYS.stream().filter(d -> left <= d).findFirst().map(d -> l.getEndDate().minusDays(d))
                    // A short lease gets no warning for a day before it began.
                    .filter(day -> !day.isBefore(l.getStartDate()))
                    .ifPresent(day -> plan(l.getCompanyId(), l.getLandlordId(), NotificationType.LEASE_ENDING,
                            l.getId(), day));
        }
    }

    /** The day is part of the unique key, so each reminder is saved once. */
    private void plan(Long companyId, Long userId, NotificationType type, Long referenceId, LocalDate day) {
        Instant at = day.atTime(DAY_STARTS).atZone(clock.getZone()).toInstant();
        try {
            transaction.executeWithoutResult(status -> {
                if (!notificationRepository.existsByUserIdAndTypeAndReferenceIdAndScheduledFor(userId, type,
                        referenceId, at)) {
                    notificationRepository.save(new Notification(companyId, userId, type, referenceId, at));
                }
            });
        } catch (RuntimeException e) {
            log.error("Could not plan {} for {}", type, referenceId, e);
        }
    }

    @Override
    public void sendDue(Instant now) {
        LocalTime time = LocalTime.ofInstant(now, clock.getZone());
        boolean day = !time.isBefore(DAY_STARTS) && time.isBefore(DAY_ENDS);
        List<NotificationType> types = Stream.of(NotificationType.values()).filter(t -> day || !t.isReminder())
                .toList();
        for (Long id : notificationRepository.findDue(now, types, PageRequest.of(0, BATCH))) {
            try {
                send(id, now);
            } catch (RuntimeException e) {
                log.error("Could not send notification {}", id, e);
                transaction.executeWithoutResult(status ->
                        notificationRepository.findById(id).ifPresent(n -> n.failed(now)));
            }
        }
    }

    /** The email goes out between two short transactions, because a slow mail server must not hold the database. */
    private void send(Long id, Instant now) {
        Optional<Email> email = transaction.execute(status -> {
            Notification n = notificationRepository.findById(id).orElseThrow();
            Optional<Email> written = userRepository.findByIdAndCompanyId(n.getUserId(), n.getCompanyId())
                    .filter(User::isActive)
                    .flatMap(user -> writer.write(n, user, LocalDate.ofInstant(now, clock.getZone())));
            if (written.isEmpty()) {
                n.skip();
            }
            return written;
        });
        email.ifPresent(e -> {
            mailSender.send(e.to(), e.subject(), e.text());
            transaction.executeWithoutResult(status -> notificationRepository.findById(id).orElseThrow().sent(now));
        });
    }
}
