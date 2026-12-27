package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.audit.AuditLogResponse;
import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.entity.Unit;
import java.math.BigDecimal;

public interface AuditService {
    /** Must be called inside the transaction that makes the change. */
    void rentChanged(Unit unit, String propertyName, BigDecimal oldRent, BigDecimal newRent);

    PageResponse<AuditLogResponse> list(int page, int size);
}
