package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.report.IncomeReportResponse;
import com.rentnest.rentnest.dto.report.MonthReportResponse;
import java.time.LocalDate;

public interface ReportService {
    MonthReportResponse thisMonth();

    /** Without dates, it covers this month and the five before it. */
    IncomeReportResponse income(LocalDate from, LocalDate to, Long propertyId);
}
