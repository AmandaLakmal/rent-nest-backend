package com.rentnest.rentnest.dto.lease;

import java.time.LocalDate;

public record EndingLeaseResponse(Long id, String tenantName, String unitName, String propertyName, LocalDate endDate,
        long daysLeft) {
}
