package com.rentnest.rentnest.dto.payment;

import com.rentnest.rentnest.entity.enums.InvoiceStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * @param balance what is still to pay, never below 0
 * @param waiting slips that staff have not checked yet
 * @param available the most that can be paid now
 * @param overpaid money received above the total, for staff to settle
 */
public record InvoiceSummaryResponse(Long id, Long leaseId, LocalDate period, LocalDate dueDate, InvoiceStatus status,
        boolean late, BigDecimal total, BigDecimal paid, BigDecimal balance, BigDecimal waiting, BigDecimal available,
        BigDecimal overpaid, String tenantName, String unitName, String propertyName) {
}
