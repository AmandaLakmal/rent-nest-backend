package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.repository.LeaseRepository;
import com.rentnest.rentnest.repository.LeaseRepository.LeaseRow;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Finds leases for the services, with the permission check in one place. */
@Component
@RequiredArgsConstructor
class LeaseFinder {
    private final LeaseRepository leaseRepository;
    private final UnitRepository unitRepository;
    private final CurrentUserProvider currentUser;

    /** For staff and for the tenant of the lease. */
    LeaseRow readable(Long id) {
        return leaseRepository.findReadable(id, scope()).orElseThrow(LeaseFinder::notFound);
    }

    /** Checks that this member of staff may change the lease. */
    void checkManaged(Long id) {
        leaseRepository.findManagedUnitId(id, scope()).orElseThrow(LeaseFinder::notFound);
    }

    /**
     * For staff. Locks the unit before the lease is read, so all changes to the leases of one unit happen one after
     * the other and each one sees the newest data. Call it first in the transaction.
     */
    Lease forChange(Long id) {
        Long unitId = leaseRepository.findManagedUnitId(id, scope()).orElseThrow(LeaseFinder::notFound);
        Long companyId = currentUser.get().companyId();
        unitRepository.findLocked(unitId, companyId).orElseThrow(LeaseFinder::notFound);
        return leaseRepository.findByIdAndCompanyId(id, companyId).orElseThrow(LeaseFinder::notFound);
    }

    /** After a renewal starts counting, the deposit and the move-out record belong to the new lease. */
    void checkNotRenewed(Lease lease) {
        leaseRepository.findByCompanyIdAndRenewedFromId(lease.getCompanyId(), lease.getId())
                .filter(next -> !next.isDraft())
                .ifPresent(next -> {
                    throw new BusinessRuleException("This lease was renewed. Use the new lease instead");
                });
    }

    private PropertyScope scope() {
        return PropertyScope.of(currentUser.get());
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Lease not found");
    }
}
