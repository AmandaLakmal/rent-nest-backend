package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.report.IncomeReportResponse;
import com.rentnest.rentnest.dto.report.MonthReportResponse;
import com.rentnest.rentnest.security.StaffOnly;
import com.rentnest.rentnest.service.ReportService;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@StaffOnly
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService reportService;

    @GetMapping("/summary")
    public MonthReportResponse summary() {
        return reportService.thisMonth();
    }

    @GetMapping("/income")
    public IncomeReportResponse income(@RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to, @RequestParam(required = false) Long propertyId) {
        return reportService.income(from, to, propertyId);
    }
}
