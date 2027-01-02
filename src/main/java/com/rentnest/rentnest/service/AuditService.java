package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.audit.AuditLogResponse;
import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.entity.DepositDeduction;
import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.Payment;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.enums.AuditAction;
import java.math.BigDecimal;

public interface AuditService {
    /** Must be called inside the transaction that makes the change. */
    void rentChanged(Unit unit, String propertyName, BigDecimal oldRent, BigDecimal newRent);

    /** Must be called inside the transaction that makes the change. */
    void depositChanged(AuditAction action, Unit unit, String propertyName, Lease lease);

    /** Must be called inside the transaction that makes the change. */
    void deductionChanged(AuditAction action, Unit unit, String propertyName, DepositDeduction deduction);

    /** Must be called inside the transaction that makes the change. */
    void paymentReviewed(AuditAction action, Unit unit, String propertyName, String tenantName, Payment payment);

    PageResponse<AuditLogResponse> list(int page, int size);
}
