package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.config.AppProperties;
import com.rentnest.rentnest.entity.MaintenanceHistory;
import com.rentnest.rentnest.entity.MaintenanceRequest;
import com.rentnest.rentnest.entity.Notification;
import com.rentnest.rentnest.entity.Payment;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.NotificationType;
import com.rentnest.rentnest.entity.enums.PaymentStatus;
import com.rentnest.rentnest.entity.enums.RepairUrgency;
import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.repository.CompanyRepository;
import com.rentnest.rentnest.repository.InvoiceRepository;
import com.rentnest.rentnest.repository.LeaseRepository;
import com.rentnest.rentnest.repository.MaintenanceHistoryRepository;
import com.rentnest.rentnest.repository.MaintenanceRequestRepository;
import com.rentnest.rentnest.repository.MaintenanceRequestRepository.RepairRow;
import com.rentnest.rentnest.repository.PaymentRepository;
import com.rentnest.rentnest.service.impl.InvoiceCalculator.Totals;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Writes each email from the newest data, just before it is sent. */
@Component
@RequiredArgsConstructor
class NotificationWriter {
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final LeaseRepository leaseRepository;
    private final MaintenanceRequestRepository repairRepository;
    private final MaintenanceHistoryRepository historyRepository;
    private final CompanyRepository companyRepository;
    private final InvoiceCalculator calculator;
    private final AppProperties properties;

    record Email(String to, String subject, String text) {
    }

    private record Content(String subject, String text, String path) {
    }

    /** Empty when the email is no longer needed. */
    Optional<Email> write(Notification n, User user, LocalDate today) {
        Optional<Content> content = switch (n.getType()) {
            case RENT_DUE_SOON, RENT_DUE_TODAY, RENT_LATE -> rent(n, today);
            case LEASE_ENDING -> leaseEnding(n, today);
            case SLIP_RECEIVED, PAYMENT_CONFIRMED, PAYMENT_REJECTED -> payment(n);
            case REPAIR_REPORTED, REPAIR_ASSIGNED, REPAIR_REOPENED, REPAIR_FIXED, REPAIR_CLOSED -> repair(n);
        };
        String site = properties.portalUrl(
                companyRepository.findById(n.getCompanyId()).orElseThrow().getSubdomain());
        return content.map(c -> new Email(user.getEmail(), oneLine(c.subject()),
                "Hello %s,\n\n%s\n\nOpen RentNest: %s%s".formatted(user.getFullName(), c.text(), site, c.path())));
    }

    private Optional<Content> rent(Notification n, LocalDate today) {
        return invoiceRepository.findStored(n.getReferenceId(), n.getCompanyId()).flatMap(row -> {
            Totals totals = calculator.totals(row.getInvoice().getId());
            // Paid, or covered by a slip that staff still have to check.
            if (totals.available().signum() == 0) {
                return Optional.empty();
            }
            LocalDate due = row.getInvoice().getDueDate();
            String when = due.isBefore(today) ? "was due on " + Texts.date(due)
                    : due.equals(today) ? "is due today" : "is due on " + Texts.date(due);
            String month = Texts.month(row.getInvoice().getPeriod());
            return Optional.of(new Content("Your %s bill %s".formatted(month, when),
                    "Your %s bill for %s, %s %s.\nStill to pay: %s\n\nIf you have paid, please send your bank slip."
                            .formatted(month, row.getUnit().getName(), row.getBuilding().getName(), when,
                                    Texts.rupees(totals.available())), "/tenant"));
        });
    }

    private Optional<Content> leaseEnding(Notification n, LocalDate today) {
        return leaseRepository.findStored(n.getReferenceId(), n.getCompanyId())
                .filter(row -> leaseRepository.needsDecision(row.getLease().getId()))
                .map(row -> {
                    LocalDate end = row.getLease().getEndDate();
                    long days = ChronoUnit.DAYS.between(today, end);
                    String left = days == 0 ? "today" : days == 1 ? "tomorrow" : "in %d days".formatted(days);
                    return new Content("The lease of %s ends %s".formatted(row.getUnit().getName(), left),
                            "The lease of %s for %s, %s ends %s, on %s.\n\nYou can renew it, or plan to list it again."
                                    .formatted(row.getTenant().getFullName(), row.getUnit().getName(),
                                            row.getBuilding().getName(), left, Texts.date(end)),
                            "/landlord/leases/" + row.getLease().getId());
                });
    }

    private Optional<Content> payment(Notification n) {
        return paymentRepository.findStored(n.getReferenceId(), n.getCompanyId()).flatMap(row -> {
            Payment payment = row.getPayment();
            String amount = Texts.rupees(payment.getAmount());
            String month = Texts.month(row.getInvoice().getPeriod());
            String bill = "/tenant/bills/" + row.getInvoice().getId();
            return switch (n.getType()) {
                case SLIP_RECEIVED -> payment.getStatus() != PaymentStatus.PENDING ? Optional.empty()
                        : Optional.of(new Content("Slip to check: %s from %s".formatted(amount,
                                row.getTenant().getFullName()),
                                "%s sent a bank slip of %s for the %s bill of %s, %s.".formatted(
                                        row.getTenant().getFullName(), amount, month, row.getUnit().getName(),
                                        row.getBuilding().getName()), "/landlord/payments/" + payment.getId()));
                case PAYMENT_CONFIRMED -> Optional.of(new Content("Your payment of %s is confirmed".formatted(amount),
                        "Thank you. Your payment of %s for the %s bill is confirmed.\nStill to pay on this bill: %s"
                                .formatted(amount, month, Texts.rupees(
                                        calculator.totals(row.getInvoice().getId()).balance())), bill));
                default -> Optional.of(new Content("Your slip of %s was not accepted".formatted(amount),
                        "Your slip of %s for the %s bill was not accepted.\nReason: %s\n\nYou can send another slip."
                                .formatted(amount, month, payment.getRejectionReason()), bill));
            };
        });
    }

    private Optional<Content> repair(Notification n) {
        return repairRepository.findStored(n.getReferenceId(), n.getCompanyId()).flatMap(row -> {
            MaintenanceRequest repair = row.getRepair();
            String title = repair.getTitle();
            String place = "%s, %s".formatted(row.getUnit().getName(), row.getBuilding().getName());
            String urgent = repair.getUrgency() == RepairUrgency.URGENT ? "Urgent: " : "";
            String id = String.valueOf(repair.getId());
            return switch (n.getType()) {
                case REPAIR_REPORTED -> Optional.of(new Content(urgent + "New repair at " + place,
                        "%s reported a problem at %s:\n\n%s".formatted(row.getReporter().getFullName(), place, title),
                        "/landlord/repairs/" + id));
                // The job may have gone to somebody else in the meantime.
                case REPAIR_ASSIGNED, REPAIR_REOPENED -> !n.getUserId().equals(repair.getWorkerId())
                        ? Optional.empty()
                        : Optional.of(new Content(urgent + (n.getType() == NotificationType.REPAIR_ASSIGNED
                                ? "New job at " : "Job opened again at ") + place,
                                "%s\n%s, %s".formatted(title, place, row.getBuilding().getAddress()),
                                "/worker/jobs/" + id));
                case REPAIR_FIXED -> Optional.of(new Content("Fixed: " + title,
                        "Your repair is marked as fixed: %s\n\nIf something is still wrong, you can open it again."
                                .formatted(title), path(row, id)));
                default -> Optional.of(new Content("Your report was closed: " + title,
                        "Your report was closed without a repair: %s\nReason: %s".formatted(title,
                                lastNote(repair)), path(row, id)));
            };
        });
    }

    /** Staff can report problems too. */
    private static String path(RepairRow row, String id) {
        return (row.getReporter().getRole() == Role.TENANT ? "/tenant/repairs/" : "/landlord/repairs/") + id;
    }

    private String lastNote(MaintenanceRequest repair) {
        List<MaintenanceHistory> history = historyRepository.findByCompanyIdAndRequestIdOrderById(
                repair.getCompanyId(), repair.getId());
        return history.get(history.size() - 1).getNote();
    }

    /** Names and titles are typed by users, and a line break could add headers to an email. */
    private static String oneLine(String subject) {
        return subject.replaceAll("\\s+", " ");
    }
}
