package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.entity.Invoice;
import com.rentnest.rentnest.entity.InvoiceLine;
import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.UtilityBill;
import com.rentnest.rentnest.entity.enums.InvoiceLineType;
import com.rentnest.rentnest.entity.enums.InvoiceStatus;
import com.rentnest.rentnest.entity.enums.LeaseStatus;
import com.rentnest.rentnest.entity.enums.UtilityType;
import com.rentnest.rentnest.repository.InvoiceLineRepository;
import com.rentnest.rentnest.repository.InvoiceRepository.OverdueInvoice;
import com.rentnest.rentnest.repository.InvoiceRepository;
import com.rentnest.rentnest.repository.LeaseRepository;
import com.rentnest.rentnest.repository.PaymentRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UtilityShareRepository.WaitingShare;
import com.rentnest.rentnest.repository.UtilityShareRepository;
import com.rentnest.rentnest.service.BillingService;
import com.rentnest.rentnest.service.impl.InvoiceCalculator.Totals;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingServiceImpl implements BillingService {
    private static final int DAYS_TO_PAY = 7;

    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository lineRepository;
    private final PaymentRepository paymentRepository;
    private final UtilityShareRepository shareRepository;
    private final LeaseRepository leaseRepository;
    private final UnitRepository unitRepository;
    private final InvoiceCalculator calculator;
    private final TransactionTemplate transaction;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void bill(Lease lease, LocalDate today) {
        LocalDate first = later(lease.getBillingFrom(), lease.getStartDate()).withDayOfMonth(1);
        LocalDate last = earlier(today, lease.getEndDate());
        for (LocalDate period = first; !period.isAfter(last); period = period.plusMonths(1)) {
            if (invoiceRepository.existsByLeaseIdAndPeriod(lease.getId(), period)) {
                continue;
            }
            LocalDate due = later(later(period.withDayOfMonth(lease.getDueDay()), lease.getStartDate()), today);
            Invoice invoice = invoiceRepository.save(new Invoice(lease, period, due));
            Rent rent = rent(lease, period, lease.getEndDate());
            lineRepository.save(new InvoiceLine(invoice, InvoiceLineType.RENT, rent.description(), rent.amount()));
            calculator.updateStatus(invoice);
        }
        addShares(lease, today);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void addShares(Lease lease, LocalDate today) {
        List<WaitingShare> waiting = shareRepository.findWaiting(lease.getCompanyId(), lease.getId());
        if (waiting.isEmpty()) {
            return;
        }
        invoiceRepository.findNewest(lease.getCompanyId(), lease.getId()).ifPresent(invoice -> {
            boolean another = lease.getStatus() == LeaseStatus.ACTIVE
                    && invoice.getPeriod().isBefore(lease.getEndDate().withDayOfMonth(1));
            if (another && invoice.getDueDate().isBefore(today)) {
                return; // The next bill gives the tenant more time.
            }
            if (invoice.getStatus() == InvoiceStatus.PAID) {
                invoice.setDueDate(later(invoice.getDueDate(), today.plusDays(DAYS_TO_PAY)));
            }
            for (WaitingShare w : waiting) {
                UtilityBill bill = w.getBill();
                InvoiceLine line = lineRepository.save(new InvoiceLine(invoice, InvoiceLineType.UTILITY,
                        "%s for %s, share of %s".formatted(name(bill.getType()), Texts.month(bill.getPeriod()),
                                Texts.rupees(bill.getAmount())), w.getShare().getAmount()));
                w.getShare().setInvoiceLineId(line.getId());
            }
            calculator.updateStatus(invoice);
        });
    }

    static String name(UtilityType type) {
        return type == UtilityType.WATER ? "Water" : "Electricity";
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void adjust(Lease lease, LocalDate lastDay) {
        for (Invoice invoice : invoiceRepository.findFrom(lease.getCompanyId(), lease.getId(),
                lastDay.withDayOfMonth(1))) {
            Rent rent = rent(lease, invoice.getPeriod(), lastDay);
            List<InvoiceLine> lines = lineRepository.findByInvoiceIdInOrderById(List.of(invoice.getId()));
            boolean onlyRent = lines.stream().allMatch(l -> l.getType() == InvoiceLineType.RENT);
            if (rent.amount().signum() == 0 && onlyRent
                    && paymentRepository.findByInvoiceIdInOrderById(List.of(invoice.getId())).isEmpty()) {
                lineRepository.deleteAll(lines);
                lineRepository.flush();
                invoiceRepository.delete(invoice);
                continue;
            }
            lines.stream().filter(l -> l.getType() == InvoiceLineType.RENT).forEach(l -> {
                l.setAmount(rent.amount());
                l.setDescription(rent.description());
            });
            calculator.updateStatus(invoice);
        }
    }

    @Override
    public void createInvoices(LocalDate today) {
        for (Long leaseId : leaseRepository.findBillable(today)) {
            run("bill lease", leaseId, () -> {
                // No logged-in user here, so the company comes from the stored record.
                Unit unit = unitRepository.findLockedByLease(leaseId).orElseThrow();
                Lease lease = leaseRepository.findByIdAndCompanyId(leaseId, unit.getCompanyId()).orElseThrow();
                if (lease.getStatus() == LeaseStatus.ACTIVE) {
                    bill(lease, today);
                }
            });
        }
    }

    @Override
    public void addLateFees(LocalDate today) {
        for (OverdueInvoice overdue : invoiceRepository.findOverdue(today)) {
            run("add a late fee to invoice", overdue.getId(), () -> addLateFee(overdue, today));
        }
    }

    private void addLateFee(OverdueInvoice overdue, LocalDate today) {
        Invoice invoice = invoiceRepository.findForChange(overdue.getId(), overdue.getCompanyId()).orElseThrow();
        Lease lease = leaseRepository.findByIdAndCompanyId(invoice.getLeaseId(), invoice.getCompanyId()).orElseThrow();
        List<InvoiceLine> lines = lineRepository.findByInvoiceIdInOrderById(List.of(invoice.getId()));
        Totals totals = calculator.totals(invoice.getId());
        boolean charged = lines.stream().anyMatch(l -> l.getType() == InvoiceLineType.LATE_FEE);
        // A slip that waits for review may cover the bill, so the fee waits too.
        if (charged || totals.balance().signum() == 0 || totals.waiting().signum() > 0
                || !today.isAfter(invoice.getDueDate().plusDays(lease.getLateGraceDays()))) {
            return;
        }
        lineRepository.save(new InvoiceLine(invoice, InvoiceLineType.LATE_FEE, "Late fee", lease.getLateFee()));
        calculator.updateStatus(invoice);
    }

    /** One bad record must not stop the others. The next run tries it again. */
    private void run(String what, Long id, Runnable work) {
        try {
            transaction.executeWithoutResult(status -> work.run());
        } catch (RuntimeException e) {
            log.error("Could not {} {}", what, id, e);
        }
    }

    private record Rent(BigDecimal amount, String description) {
    }

    /** A month that is only partly rented is charged by days. */
    private static Rent rent(Lease lease, LocalDate period, LocalDate lastDay) {
        int daysInMonth = period.lengthOfMonth();
        LocalDate from = later(period, lease.getStartDate());
        LocalDate to = earlier(period.withDayOfMonth(daysInMonth), lastDay);
        long days = Math.max(0, ChronoUnit.DAYS.between(from, to) + 1);
        if (days == daysInMonth) {
            return new Rent(lease.getRent(), "Rent");
        }
        return new Rent(lease.getRent().multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(daysInMonth), 2, RoundingMode.HALF_UP),
                "Rent for %d of %d days".formatted(days, daysInMonth));
    }

    private static LocalDate later(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private static LocalDate earlier(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }
}
