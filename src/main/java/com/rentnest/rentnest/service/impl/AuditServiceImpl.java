package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.audit.AuditLogResponse;
import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.entity.AuditLog;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.enums.AuditAction;
import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.repository.AuditLogRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.service.AuditService;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {
    private final AuditLogRepository auditLogRepository;
    private final CurrentUserProvider currentUser;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void rentChanged(Unit unit, String propertyName, BigDecimal oldRent, BigDecimal newRent) {
        auditLogRepository.save(new AuditLog(unit.getCompanyId(), currentUser.get().id(), unit.getPropertyId(),
                AuditAction.RENT_CHANGED, "UNIT", unit.getId(), unit.getName() + ", " + propertyName,
                oldRent.toPlainString(), newRent.toPlainString()));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> list(int page, int size) {
        CurrentUser user = currentUser.get();
        Long landlordId = user.role() == Role.COMPANY_ADMIN ? null : user.id();
        return PageResponse.of(
                auditLogRepository.search(user.companyId(), landlordId,
                        PageResponse.request(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))),
                row -> {
                    AuditLog a = row.getEntry();
                    return new AuditLogResponse(a.getId(), a.getCreatedAt(), row.getUserName(), a.getAction(),
                            a.getEntityName(), a.getOldValue(), a.getNewValue());
                });
    }
}
