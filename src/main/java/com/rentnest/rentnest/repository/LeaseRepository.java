package com.rentnest.rentnest.repository;

import static com.rentnest.rentnest.security.PropertyScope.VISIBLE;

import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.LeaseStatus;
import com.rentnest.rentnest.security.PropertyScope;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LeaseRepository extends JpaRepository<Lease, Long> {
    /** A lease with the records shown beside it. */
    interface LeaseRow {
        Lease getLease();

        Unit getUnit();

        Property getBuilding();

        User getTenant();
    }

    String FROM = " from Lease l join Unit u on u.id = l.unitId join Property p on p.id = u.propertyId"
            + " join User t on t.id = l.tenantId where ";
    /** Staff read the leases of their properties. Tenants read their own, but not drafts. */
    String READABLE = "((" + VISIBLE + ") or (l.companyId = :#{#scope.companyId} and l.tenantId = :#{#scope.userId}"
            + " and l.status <> LeaseStatus.DRAFT)) ";

    @Query("select l as lease, u as unit, p as building, t as tenant" + FROM + READABLE
            + " and (:status is null or l.status = :status)")
    Page<LeaseRow> findReadable(LeaseStatus status, PropertyScope scope, Pageable pageable);

    @Query("select l as lease, u as unit, p as building, t as tenant" + FROM + READABLE + " and l.id = :id")
    Optional<LeaseRow> findReadable(Long id, PropertyScope scope);

    /** Staff only. Returns the unit, because every change to a lease locks its unit first. */
    @Query("select l.unitId" + FROM + "l.id = :id and " + VISIBLE)
    Optional<Long> findManagedUnitId(Long id, PropertyScope scope);

    Optional<Lease> findByIdAndCompanyId(Long id, Long companyId);

    @Query("select l from Lease l where l.companyId = :companyId and l.unitId = :unitId"
            + " and l.status = LeaseStatus.ACTIVE and l.startDate <= :end and l.endDate >= :start order by l.startDate")
    List<Lease> findOverlapping(Long companyId, Long unitId, LocalDate start, LocalDate end);

    boolean existsByCompanyIdAndUnitIdAndStatus(Long companyId, Long unitId, LeaseStatus status);

    /** The next lease of a renewed lease. A cancelled renewal is not linked any more. */
    Optional<Lease> findByCompanyIdAndRenewedFromId(Long companyId, Long leaseId);

    /** Scheduled job only: it has no logged-in user, so it covers every company. */
    @Query("select l.id from Lease l where l.status = LeaseStatus.ACTIVE and l.endDate < :today order by l.id")
    List<Long> findFinished(LocalDate today);

    /** Scheduled job only: it has no logged-in user, so it covers every company. */
    @Query("select l.id from Lease l where l.status = LeaseStatus.ACTIVE and l.startDate <= :today order by l.id")
    List<Long> findBillable(LocalDate today);

    /** True when the file is a condition photo, deduction evidence or bank slip of a lease this user may read. */
    @Query("select count(l) > 0" + FROM + READABLE + " and (exists (select 1 from InspectionPhoto h"
            + " join InspectionItem i on i.id = h.itemId join Inspection s on s.id = i.inspectionId"
            + " where s.leaseId = l.id and h.fileId = :fileId)"
            + " or exists (select 1 from DepositDeduction d where d.leaseId = l.id and d.fileId = :fileId)"
            + " or exists (select 1 from Payment y join Invoice i on i.id = y.invoiceId"
            + " where i.leaseId = l.id and y.slipFileId = :fileId))")
    boolean ownsFile(Long fileId, PropertyScope scope);
}
