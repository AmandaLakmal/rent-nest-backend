package com.rentnest.rentnest.mapper;

import com.rentnest.rentnest.dto.payment.InvoiceResponse;
import com.rentnest.rentnest.dto.payment.InvoiceSummaryResponse;
import com.rentnest.rentnest.dto.payment.PaymentResponse;
import com.rentnest.rentnest.entity.Invoice;
import com.rentnest.rentnest.entity.InvoiceLine;
import com.rentnest.rentnest.entity.Payment;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

@Component
public class PaymentMapper {
    public InvoiceSummaryResponse toBill(Invoice invoice, User tenant, Unit unit, Property property, Amounts amounts,
            LocalDate today) {
        return new InvoiceSummaryResponse(invoice.getId(), invoice.getLeaseId(), invoice.getPeriod(),
                invoice.getDueDate(), invoice.getStatus(),
                amounts.balance().signum() > 0 && invoice.getDueDate().isBefore(today), amounts.total(),
                amounts.paid(), amounts.balance(), amounts.waiting(), amounts.available(), amounts.overpaid(),
                tenant.getFullName(), unit.getName(), property.getName());
    }

    public InvoiceResponse.Line toLine(InvoiceLine line) {
        return new InvoiceResponse.Line(line.getType(), line.getDescription(), line.getAmount());
    }

    public PaymentResponse toPayment(Payment payment, String reviewer, String contentType) {
        return new PaymentResponse(payment.getId(), payment.getInvoiceId(), payment.getAmount(), payment.getMethod(),
                payment.getStatus(), payment.getPaidOn(), payment.getCreatedAt(),
                payment.getSlipFileId() == null ? null : "/api/files/" + payment.getSlipFileId(),
                contentType == null ? null : contentType.equals("application/pdf") ? "PDF" : "IMAGE", reviewer,
                payment.getReviewedAt(), payment.getRejectionReason());
    }

    /** The worked-out amounts of an invoice. */
    public interface Amounts {
        BigDecimal total();

        BigDecimal paid();

        BigDecimal balance();

        BigDecimal waiting();

        BigDecimal available();

        BigDecimal overpaid();
    }
}
