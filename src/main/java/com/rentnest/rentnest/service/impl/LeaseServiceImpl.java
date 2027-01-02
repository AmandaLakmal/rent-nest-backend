package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.lease.EndingLeaseResponse;
import com.rentnest.rentnest.dto.lease.LeaseOptionsResponse;
import com.rentnest.rentnest.dto.lease.LeaseRequest;
import com.rentnest.rentnest.dto.lease.LeaseResponse;
import com.rentnest.rentnest.dto.lease.LeaseSummaryResponse;
import com.rentnest.rentnest.dto.lease.LeaseTerminateRequest;
import com.rentnest.rentnest.entity.DepositDeduction;
import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.LeaseClause;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.enums.LeaseStatus;
import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.ConflictException;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.mapper.LeaseMapper;
import com.rentnest.rentnest.mapper.PropertyMapper;
import com.rentnest.rentnest.repository.DepositDeductionRepository;
import com.rentnest.rentnest.repository.LeaseClauseRepository;
import com.rentnest.rentnest.repository.LeaseRepository.LeaseRow;
import com.rentnest.rentnest.repository.LeaseRepository;
import com.rentnest.rentnest.repository.PropertyRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import com.rentnest.rentnest.service.AuditService;
import com.rentnest.rentnest.service.BillingService;
import com.rentnest.rentnest.service.LeaseService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class LeaseServiceImpl implements LeaseService {
    private static final int WARNING_DAYS = 60;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private final LeaseRepository leaseRepository;
    private final LeaseClauseRepository clauseRepository;
    private final DepositDeductionRepository deductionRepository;
    private final UnitRepository unitRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final BillingService billingService;
    private final LeaseFinder leaseFinder;
    private final LeaseMapper leaseMapper;
    private final PropertyMapper propertyMapper;
    private final CurrentUserProvider currentUser;
    private final TransactionTemplate transaction;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<LeaseSummaryResponse> list(LeaseStatus status, int page, int size) {
        // Active leases: the next one to end is first. Others: the newest is first.
        Sort sort = status == LeaseStatus.ACTIVE ? Sort.by("l.endDate", "l.id") : Sort.by(Sort.Direction.DESC, "l.id");
        return PageResponse.of(
                leaseRepository.findReadable(status, PropertyScope.of(currentUser.get()),
                        PageResponse.request(page, size, sort)),
                leaseMapper::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public LeaseResponse get(Long id) {
        LeaseRow row = leaseFinder.readable(id);
        Lease lease = row.getLease();
        boolean tenant = currentUser.get().role() == Role.TENANT;
        Lease next = leaseRepository.findByCompanyIdAndRenewedFromId(lease.getCompanyId(), id)
                .filter(n -> !tenant || !n.isDraft()).orElse(null);
        return leaseMapper.toResponse(row, clauses(lease), next, !lease.getStartDate().isAfter(today()));
    }

    @Override
    @Transactional(readOnly = true)
    public LeaseOptionsResponse options() {
        CurrentUser user = currentUser.get();
        return new LeaseOptionsResponse(
                unitRepository.findAllVisible(PropertyScope.of(user)).stream().map(leaseMapper::toOption).toList(),
                userRepository.findByCompanyIdAndRoleInAndActiveTrueOrderByFullName(user.companyId(),
                        Set.of(Role.TENANT)).stream().map(propertyMapper::toPerson).toList());
    }

    @Override
    @Transactional
    public LeaseResponse create(LeaseRequest request) {
        Lease lease = new Lease(findUnit(request.unitId()));
        fill(lease, request);
        leaseRepository.save(lease);
        saveClauses(lease, request.clauses());
        return get(lease.getId());
    }

    @Override
    @Transactional
    public LeaseResponse update(Long id, LeaseRequest request) {
        Lease lease = findDraft(id, "Only a draft can be edited");
        if (lease.getRenewedFromId() != null) {
            if (!request.unitId().equals(lease.getUnitId())) {
                throw new InvalidFieldException("unitId", "A renewal keeps the same unit");
            }
            if (!request.tenantId().equals(lease.getTenantId())) {
                throw new InvalidFieldException("tenantId", "A renewal keeps the same tenant");
            }
        } else {
            lease.setUnitId(findUnit(request.unitId()).getId());
        }
        fill(lease, request);
        clauseRepository.removeAll(lease.getCompanyId(), id);
        saveClauses(lease, request.clauses());
        return get(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Lease lease = findDraft(id, "Only a draft can be deleted");
        clauseRepository.removeAll(lease.getCompanyId(), id);
        leaseRepository.delete(lease);
    }

    @Override
    @Transactional
    public LeaseResponse activate(Long id) {
        Lease lease = findDraft(id, "This lease is already active");
        Unit unit = unitOf(lease);
        if (unit.isArchived()) {
            throw new BusinessRuleException("This unit is archived, so it cannot be rented");
        }
        if (lease.getEndDate().isBefore(today())) {
            throw new BusinessRuleException("The last day of this lease has passed. Edit the dates first");
        }
        checkTenant(lease.getTenantId());
        checkFree(lease.getUnitId(), lease.getStartDate(), lease.getEndDate());
        lease.setStatus(LeaseStatus.ACTIVE);
        unit.setStatus(UnitStatus.OCCUPIED);
        lease.setBillingFrom(today().withDayOfMonth(1));
        billingService.bill(lease, today());
        if (lease.getRenewedFromId() != null) {
            Lease old = leaseRepository.findByIdAndCompanyId(lease.getRenewedFromId(), lease.getCompanyId())
                    .orElseThrow();
            if (old.getRent().compareTo(lease.getRent()) != 0) {
                auditService.rentChanged(unit, propertyName(unit), old.getRent(), lease.getRent());
            }
            // When the new deposit is higher, there is more to pay, so staff mark it again.
            if (lease.getDeposit().compareTo(heldDeposit(old)) <= 0) {
                lease.setDepositReceivedOn(old.getDepositReceivedOn());
                lease.setDepositMethod(old.getDepositMethod());
            }
        }
        return get(id);
    }

    @Override
    @Transactional
    public LeaseResponse terminate(Long id, LeaseTerminateRequest request) {
        Lease lease = leaseFinder.forChange(id);
        if (lease.getStatus() != LeaseStatus.ACTIVE) {
            throw new ConflictException("Only an active lease can be ended");
        }
        leaseFinder.checkNotRenewed(lease);
        lease.setTerminationReason(request.reason().trim());
        if (lease.getStartDate().isAfter(today())) {
            // Never started, so the old lease can be renewed again.
            lease.setRenewedFromId(null);
            billingService.adjust(lease, lease.getStartDate().minusDays(1));
            finish(lease, LeaseStatus.TERMINATED);
            return get(id);
        }
        LocalDate lastDay = request.lastDay();
        if (lastDay == null) {
            throw new InvalidFieldException("lastDay", "Choose the last day");
        }
        if (lastDay.isBefore(lease.getStartDate()) || lastDay.isAfter(lease.getEndDate())) {
            throw new InvalidFieldException("lastDay", "Choose a day from %s to %s".formatted(
                    DATE.format(lease.getStartDate()), DATE.format(lease.getEndDate())));
        }
        lease.setEndDate(lastDay);
        billingService.adjust(lease, lastDay);
        if (lastDay.isBefore(today())) {
            finish(lease, LeaseStatus.TERMINATED);
        }
        return get(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EndingLeaseResponse> ending() {
        LocalDate today = today();
        return leaseRepository.findEnding(today, today.plusDays(WARNING_DAYS), PropertyScope.of(currentUser.get()))
                .stream().map(row -> leaseMapper.toEnding(row, today)).toList();
    }

    @Override
    @Transactional
    public LeaseResponse relist(Long id, boolean relist) {
        Lease lease = leaseFinder.forChange(id);
        if (lease.getStatus() != LeaseStatus.ACTIVE) {
            throw new BusinessRuleException("Only the unit of an active lease can be planned");
        }
        leaseFinder.checkNotRenewed(lease);
        lease.setRelist(relist);
        return get(id);
    }

    @Override
    @Transactional
    public LeaseResponse renew(Long id) {
        Lease old = leaseFinder.forChange(id);
        if (old.getStatus() != LeaseStatus.ACTIVE && old.getStatus() != LeaseStatus.ENDED) {
            throw new BusinessRuleException("Only an active or ended lease can be renewed");
        }
        if (old.getTerminationReason() != null) {
            throw new BusinessRuleException("This lease is being ended early. Create a new lease instead");
        }
        if (leaseRepository.findByCompanyIdAndRenewedFromId(old.getCompanyId(), id).isPresent()) {
            throw new ConflictException("This lease already has a renewal. Open the new lease");
        }
        Unit unit = unitOf(old);
        if (unit.isArchived()) {
            throw new BusinessRuleException("This unit is archived, so it cannot be rented");
        }
        Lease next = new Lease(unit);
        next.setTenantId(old.getTenantId());
        next.setStartDate(old.getEndDate().plusDays(1));
        next.setEndDate(next.getStartDate().plus(Period.between(old.getStartDate(), next.getStartDate())).minusDays(1));
        next.setRent(old.getRent());
        next.setDeposit(heldDeposit(old));
        next.setDueDay(old.getDueDay());
        next.setLateFee(old.getLateFee());
        next.setLateGraceDays(old.getLateGraceDays());
        next.setOccupants(old.getOccupants());
        next.setRenewedFromId(id);
        leaseRepository.save(next);
        saveClauses(next, clauses(old));
        return get(next.getId());
    }

    @Override
    public void endFinished() {
        LocalDate today = today();
        for (Long id : leaseRepository.findFinished(today)) {
            try {
                transaction.executeWithoutResult(status -> endFinished(id, today));
            } catch (RuntimeException e) {
                // One bad record must not stop the others. The next run tries it again.
                log.error("Could not end lease {}", id, e);
            }
        }
    }

    private void endFinished(Long id, LocalDate today) {
        // No logged-in user here, so the company comes from the stored record.
        Unit unit = unitRepository.findLockedByLease(id).orElseThrow();
        Lease lease = leaseRepository.findByIdAndCompanyId(id, unit.getCompanyId()).orElseThrow();
        if (lease.getStatus() == LeaseStatus.ACTIVE && lease.getEndDate().isBefore(today)) {
            finish(lease, lease.getTerminationReason() == null ? LeaseStatus.ENDED : LeaseStatus.TERMINATED);
        }
    }

    /** The unit is listed by itself only when staff planned that. Otherwise they can prepare it first. */
    private void finish(Lease lease, LeaseStatus status) {
        lease.setStatus(status);
        leaseRepository.flush();
        billingService.addShares(lease, today());
        if (!leaseRepository.existsByCompanyIdAndUnitIdAndStatus(lease.getCompanyId(), lease.getUnitId(),
                LeaseStatus.ACTIVE)) {
            unitOf(lease).setStatus(lease.isRelist() ? UnitStatus.AVAILABLE : UnitStatus.UNLISTED);
        }
    }

    private void fill(Lease lease, LeaseRequest request) {
        if (!request.endDate().isAfter(request.startDate())) {
            throw new InvalidFieldException("endDate", "The last day must be after the first day");
        }
        checkTenant(request.tenantId());
        checkFree(lease.getUnitId(), request.startDate(), request.endDate());
        lease.setTenantId(request.tenantId());
        lease.setStartDate(request.startDate());
        lease.setEndDate(request.endDate());
        lease.setRent(request.rent().setScale(2));
        lease.setDeposit(request.deposit().setScale(2));
        lease.setDueDay(request.dueDay());
        lease.setLateFee(request.lateFee().setScale(2));
        lease.setLateGraceDays(request.lateGraceDays());
        lease.setOccupants(request.occupants());
    }

    private void checkFree(Long unitId, LocalDate start, LocalDate end) {
        leaseRepository.findOverlapping(currentUser.get().companyId(), unitId, start, end).stream().findFirst()
                .ifPresent(other -> {
                    throw new ConflictException(other.getStartDate().isAfter(start)
                            ? "This unit already has a lease from %s. Choose an earlier last day"
                                    .formatted(DATE.format(other.getStartDate()))
                            : "This unit already has a lease until %s. Choose a later first day"
                                    .formatted(DATE.format(other.getEndDate())));
                });
    }

    private void checkTenant(Long tenantId) {
        userRepository.findByIdAndCompanyId(tenantId, currentUser.get().companyId())
                .filter(u -> u.isActive() && u.getRole() == Role.TENANT)
                .orElseThrow(() -> new InvalidFieldException("tenantId", "Choose an active tenant from the list"));
    }

    private Lease findDraft(Long id, String message) {
        Lease lease = leaseFinder.forChange(id);
        if (!lease.isDraft()) {
            throw new ConflictException(message);
        }
        return lease;
    }

    private Unit findUnit(Long id) {
        return unitRepository.findVisible(id, PropertyScope.of(currentUser.get()))
                .orElseThrow(() -> new InvalidFieldException("unitId", "Choose a unit from the list"));
    }

    private Unit unitOf(Lease lease) {
        return unitRepository.findLocked(lease.getUnitId(), lease.getCompanyId()).orElseThrow();
    }

    private String propertyName(Unit unit) {
        return propertyRepository.findByIdAndCompanyId(unit.getPropertyId(), unit.getCompanyId()).orElseThrow()
                .getName();
    }

    private void saveClauses(Lease lease, List<String> texts) {
        for (int i = 0; i < texts.size(); i++) {
            clauseRepository.save(new LeaseClause(lease, i + 1, texts.get(i).trim()));
        }
    }

    private List<String> clauses(Lease lease) {
        return clauseRepository.findByCompanyIdAndLeaseIdOrderByClauseNumber(lease.getCompanyId(), lease.getId())
                .stream().map(LeaseClause::getText).toList();
    }

    private BigDecimal heldDeposit(Lease lease) {
        return deductionRepository.findByCompanyIdAndLeaseIdOrderById(lease.getCompanyId(), lease.getId()).stream()
                .map(DepositDeduction::getAmount).reduce(lease.getDeposit(), BigDecimal::subtract);
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
