package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.entity.Invoice;
import com.rentnest.rentnest.entity.InvoiceLine;
import com.rentnest.rentnest.entity.Payment;
import com.rentnest.rentnest.entity.enums.InvoiceStatus;
import com.rentnest.rentnest.entity.enums.PaymentMethod;
import com.rentnest.rentnest.entity.enums.PaymentStatus;
import com.rentnest.rentnest.mapper.PaymentMapper;
import com.rentnest.rentnest.repository.InvoiceLineRepository;
import com.rentnest.rentnest.repository.PaymentRepository;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The only place that works out what is paid and what is still to pay. */
@Component
@RequiredArgsConstructor
class InvoiceCalculator {
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final InvoiceLineRepository lineRepository;
    private final PaymentRepository paymentRepository;

    /**
     * @param paid confirmed payments only
     * @param waiting slips that nobody has checked yet
     */
    record Totals(BigDecimal total, BigDecimal paid, BigDecimal waiting) implements PaymentMapper.Amounts {
        @Override
        public BigDecimal balance() {
            return total.subtract(paid).max(ZERO);
        }

        @Override
        public BigDecimal overpaid() {
            return paid.subtract(total).max(ZERO);
        }

        /** The most a tenant can pay now. */
        @Override
        public BigDecimal available() {
            return balance().subtract(waiting).max(ZERO);
        }

        InvoiceStatus status() {
            if (balance().signum() == 0) {
                return InvoiceStatus.PAID;
            }
            return paid.signum() > 0 ? InvoiceStatus.PART_PAID : InvoiceStatus.UNPAID;
        }
    }

    Map<Long, Totals> totals(Collection<Long> invoiceIds) {
        Map<Long, List<InvoiceLine>> lines = lineRepository.findByInvoiceIdInOrderById(invoiceIds).stream()
                .collect(Collectors.groupingBy(InvoiceLine::getInvoiceId));
        Map<Long, List<Payment>> payments = paymentRepository.findByInvoiceIdInOrderById(invoiceIds).stream()
                .collect(Collectors.groupingBy(Payment::getInvoiceId));
        return invoiceIds.stream().collect(Collectors.toMap(Function.identity(),
                id -> totals(lines.getOrDefault(id, List.of()), payments.getOrDefault(id, List.of()))));
    }

    Totals totals(Long invoiceId) {
        return totals(List.of(invoiceId)).get(invoiceId);
    }

    Totals totals(List<InvoiceLine> lines, List<Payment> payments) {
        return new Totals(sum(lines.stream().map(InvoiceLine::getAmount)),
                sum(payments.stream().filter(p -> p.getStatus() == PaymentStatus.CONFIRMED).map(Payment::getAmount)),
                // An unfinished online payment does not hold any balance.
                sum(payments.stream().filter(p -> p.getStatus() == PaymentStatus.PENDING
                        && p.getMethod() == PaymentMethod.SLIP).map(Payment::getAmount)));
    }

    /** Call it after every change to the lines or payments, with the invoice locked. */
    void updateStatus(Invoice invoice) {
        invoice.setStatus(totals(invoice.getId()).status());
    }

    private static BigDecimal sum(Stream<BigDecimal> amounts) {
        return amounts.reduce(ZERO, BigDecimal::add);
    }
}
