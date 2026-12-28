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

    String ROW = "select l as lease, u as unit, p as building, t as tenant" + FROM;
    /** Active leases that nobody has renewed, ended early or planned to list again. */
    String UNDECIDED = "l.status = LeaseStatus.ACTIVE and l.terminationReason is null and l.relist = false"
            + " and not exists (select 1 from Lease x where x.renewedFromId = l.id and x.status <> LeaseStatus.DRAFT)";

    @Query(ROW + READABLE
            + " and (:status is null or l.status = :status)")
    Page<LeaseRow> findReadable(LeaseStatus status, PropertyScope scope, Pageable pageable);

    @Query(ROW + READABLE + " and l.id = :id")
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
    @Query("select l.id from Lease l where l.status = LeaseStatus.ACTIVE and l.endDate < :today" + CompanyRepository.ON + "order by l.id")
    List<Long> findFinished(LocalDate today);

    /** Scheduled job only: it has no logged-in user, so it covers every company. */
    @Query("select l.id from Lease l where l.status = LeaseStatus.ACTIVE and l.startDate <= :today"
            + CompanyRepository.ON + "order by l.id")
    List<Long> findBillable(LocalDate today);

    /** Leases this tenant is living under today. */
    @Query(ROW + "l.companyId = :companyId and l.tenantId = :tenantId and l.status = LeaseStatus.ACTIVE"
            + " and l.startDate <= :today and l.endDate >= :today order by l.id")
    List<LeaseRow> findCurrentOfTenant(Long companyId, Long tenantId, LocalDate today);

    /** Leases that were running between these days. A cancelled lease has no invoice, so it is left out. */
    @Query(ROW + "l.companyId = :companyId and p.id = :propertyId and l.status <> LeaseStatus.DRAFT"
            + " and l.startDate <= :last and l.endDate >= :first"
            + " and exists (select 1 from Invoice i where i.leaseId = l.id) order by u.name, l.id")
    List<LeaseRow> findSharing(Long companyId, Long propertyId, LocalDate first, LocalDate last);

    /** Emails only, which have no logged-in user. */
    @Query(ROW + "l.id = :id and l.companyId = :companyId")
    Optional<LeaseRow> findStored(Long id, Long companyId);

    @Query(ROW + VISIBLE + " and l.endDate between :today and :until and " + UNDECIDED + " order by l.endDate, l.id")
    List<LeaseRow> findEnding(LocalDate today, LocalDate until, PropertyScope scope);

    /** Scheduled job only: it has no logged-in user, so it covers every company. */
    @Query("select l.id as id, l.companyId as companyId, p.landlordId as landlordId, l.startDate as startDate,"
            + " l.endDate as endDate" + FROM + "l.endDate between :today and :until and " + UNDECIDED
            + CompanyRepository.ON + "order by l.id")
    List<EndingLease> findEnding(LocalDate today, LocalDate until);

    /** Scheduled job only: checked again just before a warning is sent. */
    @Query("select count(l) > 0 from Lease l where l.id = :id and " + UNDECIDED)
    boolean needsDecision(Long id);

    interface EndingLease {
        Long getId();

        Long getCompanyId();

        Long getLandlordId();

        LocalDate getStartDate();

        LocalDate getEndDate();
    }

    /** True when the file is a condition photo, deduction evidence or bank slip of a lease this user may read. */
    @Query("select count(l) > 0" + FROM + READABLE + " and (exists (select 1 from InspectionPhoto h"
            + " join InspectionItem i on i.id = h.itemId join Inspection s on s.id = i.inspectionId"
            + " where s.leaseId = l.id and h.fileId = :fileId)"
            + " or exists (select 1 from DepositDeduction d where d.leaseId = l.id and d.fileId = :fileId)"
            + " or exists (select 1 from Payment y join Invoice i on i.id = y.invoiceId"
            + " where i.leaseId = l.id and y.slipFileId = :fileId))")
    boolean ownsFile(Long fileId, PropertyScope scope);
}
