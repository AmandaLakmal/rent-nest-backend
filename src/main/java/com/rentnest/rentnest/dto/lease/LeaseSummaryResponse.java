package com.rentnest.rentnest.dto.lease;

import com.rentnest.rentnest.entity.enums.LeaseStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public record LeaseSummaryResponse(Long id, LeaseStatus status, String unitName, String propertyName,
        String tenantName, LocalDate startDate, LocalDate endDate, BigDecimal rent, boolean endingEarly) {
}
