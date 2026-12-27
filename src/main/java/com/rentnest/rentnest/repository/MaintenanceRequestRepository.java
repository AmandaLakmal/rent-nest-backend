package com.rentnest.rentnest.repository;

import static com.rentnest.rentnest.security.PropertyScope.VISIBLE;

import com.rentnest.rentnest.entity.MaintenanceRequest;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.RepairStatus;
import com.rentnest.rentnest.security.PropertyScope;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequest, Long> {
    /** A repair with the records shown beside it. The worker is empty until somebody is assigned. */
    interface RepairRow {
        MaintenanceRequest getRepair();

        Unit getUnit();

        Property getBuilding();

        User getReporter();

        User getWorker();
    }

    String REPAIRS = " from MaintenanceRequest r join Unit u on u.id = r.unitId join Property p on p.id = u.propertyId"
            + " join User t on t.id = r.reportedBy left join User w on w.id = r.workerId where ";
    String FIELDS = "select r as repair, u as unit, p as building, t as reporter, w as worker" + REPAIRS;
    /** Staff: repairs of their properties. Tenants: what they reported. Workers: jobs they have now. */
    String READABLE_REPAIR = "((" + VISIBLE + ") or (r.companyId = :#{#scope.companyId}"
            + " and :#{#scope.all or #scope.owned or #scope.managed} = false"
            + " and (r.reportedBy = :#{#scope.userId} or r.workerId = :#{#scope.userId}))) ";

    @Query(FIELDS + READABLE_REPAIR + " and r.status in :statuses")
    Page<RepairRow> findReadable(Collection<RepairStatus> statuses, PropertyScope scope, Pageable pageable);

    @Query(FIELDS + READABLE_REPAIR + " and r.id = :id")
    Optional<RepairRow> findReadable(Long id, PropertyScope scope);

    /** Emails only, which have no logged-in user. */
    @Query(FIELDS + "r.id = :id and r.companyId = :companyId")
    Optional<RepairRow> findStored(Long id, Long companyId);

    /** Staff only. Costs of finished work, by the time it was last marked as fixed. */
    @Query("select p.id as propertyId, p.name as propertyName, sum(r.cost) as amount" + REPAIRS + VISIBLE
            + " and r.cost > 0 and r.status in (RepairStatus.FIXED, RepairStatus.CLOSED)"
            + " and (:propertyId is null or p.id = :propertyId)"
            + " and (select max(h.createdAt) from MaintenanceHistory h where h.requestId = r.id"
            + " and h.newStatus = RepairStatus.FIXED) >= :from"
            + " and (select max(h.createdAt) from MaintenanceHistory h where h.requestId = r.id"
            + " and h.newStatus = RepairStatus.FIXED) < :until group by p.id, p.name")
    List<CostRow> sumCosts(Instant from, Instant until, Long propertyId, PropertyScope scope);

    interface CostRow {
        Long getPropertyId();

        String getPropertyName();

        BigDecimal getAmount();
    }

    /** Lock it first, then check the permission, so the check sees the newest worker and status. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from MaintenanceRequest r where r.id = :id and r.companyId = :companyId")
    Optional<MaintenanceRequest> findForChange(Long id, Long companyId);

    @Query("select count(r) > 0" + REPAIRS + READABLE_REPAIR
            + " and exists (select 1 from MaintenancePhoto h where h.requestId = r.id and h.fileId = :fileId)")
    boolean ownsFile(Long fileId, PropertyScope scope);
}
