package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.lease.DeductionRequest;
import com.rentnest.rentnest.dto.lease.DepositResponse;
import com.rentnest.rentnest.entity.DepositDeduction;
import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.AuditAction;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.LeaseMapper;
import com.rentnest.rentnest.repository.DepositDeductionRepository;
import com.rentnest.rentnest.repository.PropertyRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.service.AuditService;
import com.rentnest.rentnest.service.DeductionService;
import com.rentnest.rentnest.service.FileService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class DeductionServiceImpl implements DeductionService {
    private final DepositDeductionRepository deductionRepository;
    private final UnitRepository unitRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final LeaseFinder leaseFinder;
    private final FileService fileService;
    private final AuditService auditService;
    private final LeaseMapper leaseMapper;
    private final CurrentUserProvider currentUser;
    private final TransactionTemplate transaction;

    @Override
    @Transactional(readOnly = true)
    public DepositResponse get(Long leaseId) {
        Lease lease = leaseFinder.readable(leaseId).getLease();
        List<DepositDeduction> items = items(lease);
        Map<Long, String> names = userRepository.findByCompanyIdAndIdIn(lease.getCompanyId(),
                items.stream().map(DepositDeduction::getCreatedBy).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));
        return leaseMapper.toDeposit(lease, items, total(items), names);
    }

    @Override
    public DepositResponse add(Long leaseId, DeductionRequest request) {
        leaseFinder.checkManaged(leaseId);
        if (request.file() == null || request.file().isEmpty()) {
            transaction.executeWithoutResult(status -> save(leaseId, request, null));
        } else {
            fileService.savePhoto(request.file(), fileId -> save(leaseId, request, fileId));
        }
        return get(leaseId);
    }

    @Override
    public void remove(Long id) {
        fileService.deleteFiles(() -> {
            Long companyId = currentUser.get().companyId();
            Long leaseId = deductionRepository.findLeaseId(id, companyId)
                    .orElseThrow(DeductionServiceImpl::notFound);
            Lease lease = leaseFinder.forChange(leaseId);
            leaseFinder.checkNotRenewed(lease);
            DepositDeduction deduction = deductionRepository.findByIdAndCompanyId(id, companyId)
                    .orElseThrow(DeductionServiceImpl::notFound);
            deductionRepository.delete(deduction);
            deductionRepository.flush();
            audit(AuditAction.DEDUCTION_REMOVED, lease, deduction);
            return deduction.getFileId() == null ? List.of() : List.of(deduction.getFileId());
        });
    }

    private DepositDeduction save(Long leaseId, DeductionRequest request, Long fileId) {
        Lease lease = leaseFinder.forChange(leaseId);
        if (lease.isDraft()) {
            throw new BusinessRuleException("Activate the lease first");
        }
        leaseFinder.checkNotRenewed(lease);
        BigDecimal left = lease.getDeposit().subtract(total(items(lease)));
        if (request.amount().compareTo(left) > 0) {
            throw new BusinessRuleException("Only Rs. %,.2f of the deposit is left. Enter a smaller amount"
                    .formatted(left).replace(".00 ", " "));
        }
        DepositDeduction deduction = deductionRepository.save(new DepositDeduction(lease,
                request.amount().setScale(2), request.reason().trim(), fileId, currentUser.get().id()));
        audit(AuditAction.DEDUCTION_ADDED, lease, deduction);
        return deduction;
    }

    private void audit(AuditAction action, Lease lease, DepositDeduction deduction) {
        Unit unit = unitRepository.findLocked(lease.getUnitId(), lease.getCompanyId()).orElseThrow();
        String property = propertyRepository.findByIdAndCompanyId(unit.getPropertyId(), unit.getCompanyId())
                .orElseThrow().getName();
        auditService.deductionChanged(action, unit, property, deduction);
    }

    private List<DepositDeduction> items(Lease lease) {
        return deductionRepository.findByCompanyIdAndLeaseIdOrderById(lease.getCompanyId(), lease.getId());
    }

    private static BigDecimal total(List<DepositDeduction> items) {
        return items.stream().map(DepositDeduction::getAmount).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Deduction not found");
    }
}
