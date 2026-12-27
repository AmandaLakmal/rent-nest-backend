package com.rentnest.rentnest.dto.utility;

import com.rentnest.rentnest.entity.enums.SplitMethod;
import com.rentnest.rentnest.entity.enums.UtilityType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record UtilityBillResponse(Long id, UtilityType type, LocalDate period, BigDecimal amount,
        SplitMethod splitMethod, String propertyName, List<Share> shares) {
    /** @param invoiceId the tenant's bill it is on, or empty while it waits for the next one */
    public record Share(Long leaseId, String tenantName, String unitName, int occupants, BigDecimal percentage,
            BigDecimal amount, Long invoiceId) {
    }
}
