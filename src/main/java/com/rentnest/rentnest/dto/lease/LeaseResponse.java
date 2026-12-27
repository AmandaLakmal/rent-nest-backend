package com.rentnest.rentnest.dto.lease;

import com.rentnest.rentnest.entity.enums.LeaseStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * @param started false when an active lease begins in the future
 * @param relist the unit is listed again when this lease ends
 * @param nextLeaseId the renewal of this lease, if there is one this user may see
 */
public record LeaseResponse(Long id, LeaseStatus status, boolean started, Long unitId, String unitName,
        Long propertyId, String propertyName, String address, Tenant tenant, LocalDate startDate, LocalDate endDate,
        BigDecimal rent, BigDecimal deposit, int dueDay, BigDecimal lateFee, int lateGraceDays, int occupants,
        List<String> clauses, String terminationReason, Long renewedFromId, Long nextLeaseId,
        LeaseStatus nextLeaseStatus, boolean relist) {
    public record Tenant(Long id, String fullName, String email, String phone) {
    }
}
