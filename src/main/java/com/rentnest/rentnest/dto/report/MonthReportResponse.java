package com.rentnest.rentnest.dto.report;

import com.rentnest.rentnest.dto.payment.InvoiceSummaryResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * This month's bills. The four parts always add up to {@code billed}.
 *
 * @param waiting slips that staff have not checked yet
 * @param toCome not paid and not due yet
 * @param open bills still to pay, late ones first. Only the first few
 * @param warnings tenants who paid later each month
 */
public record MonthReportResponse(LocalDate month, BigDecimal billed, BigDecimal paid, BigDecimal waiting,
        BigDecimal toCome, BigDecimal late, int bills, int openBills, List<InvoiceSummaryResponse> open,
        List<LateWarning> warnings) {
    /** @param daysLate days after the due date for the last three paid bills, the oldest first. Below 0 is early */
    public record LateWarning(Long leaseId, String tenantName, String unitName, String propertyName,
            List<Integer> daysLate) {
    }
}
