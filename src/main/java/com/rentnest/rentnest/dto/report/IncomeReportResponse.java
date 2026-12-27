package com.rentnest.rentnest.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * @param income confirmed payments that were paid in these days
 * @param repairCosts repairs that were fixed in these days
 * @param unpaid still to pay today, whatever the dates are
 * @param late the part of unpaid that is past its due date
 */
public record IncomeReportResponse(LocalDate from, LocalDate to, BigDecimal income, BigDecimal repairCosts,
        BigDecimal unpaid, BigDecimal late, long units, long emptyUnits, List<Month> months, List<Building> properties) {
    public record Month(LocalDate month, BigDecimal income) {
    }

    public record Building(Long id, String name, BigDecimal income, BigDecimal repairCosts, BigDecimal unpaid,
            long units, long emptyUnits) {
    }
}
