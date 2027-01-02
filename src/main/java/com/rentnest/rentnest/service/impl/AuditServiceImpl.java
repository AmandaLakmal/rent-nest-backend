package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.audit.AuditLogResponse;
import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.entity.AuditLog;
import com.rentnest.rentnest.entity.DepositDeduction;
import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.Payment;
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
    private static final int MAX_NAME = 255;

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
    @Transactional(propagation = Propagation.MANDATORY)
    public void depositChanged(AuditAction action, Unit unit, String propertyName, Lease lease) {
        String amount = lease.getDeposit().toPlainString();
        boolean received = action == AuditAction.DEPOSIT_RECEIVED;
        auditLogRepository.save(new AuditLog(unit.getCompanyId(), currentUser.get().id(), unit.getPropertyId(),
                action, "LEASE", lease.getId(), shorten(unit.getName() + ", " + propertyName),
                received ? null : amount, received ? amount : null));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void deductionChanged(AuditAction action, Unit unit, String propertyName, DepositDeduction deduction) {
        String name = "%s, %s (%s)".formatted(unit.getName(), propertyName, deduction.getReason());
        String amount = deduction.getAmount().toPlainString();
        boolean added = action == AuditAction.DEDUCTION_ADDED;
        auditLogRepository.save(new AuditLog(unit.getCompanyId(), currentUser.get().id(), unit.getPropertyId(),
                action, "DEDUCTION", deduction.getId(),
                shorten(name), added ? null : amount, added ? amount : null));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void paymentReviewed(AuditAction action, Unit unit, String propertyName, String tenantName,
            Payment payment) {
        auditLogRepository.save(new AuditLog(unit.getCompanyId(), currentUser.get().id(), unit.getPropertyId(),
                action, "PAYMENT", payment.getId(),
                shorten("%s, %s, %s".formatted(tenantName, unit.getName(), propertyName)), null,
                payment.getAmount().toPlainString()));
    }

    private static String shorten(String name) {
        return name.length() > MAX_NAME ? name.substring(0, MAX_NAME - 1) + "…" : name;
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
