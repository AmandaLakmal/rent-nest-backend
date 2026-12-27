package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.UtilityBill;
import com.rentnest.rentnest.entity.UtilityShare;
import com.rentnest.rentnest.entity.enums.UtilityType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UtilityShareRepository extends JpaRepository<UtilityShare, Long> {
    interface ShareRow {
        UtilityShare getShare();

        Lease getLease();

        Unit getUnit();

        User getTenant();

        Long getInvoiceId();
    }

    interface WaitingShare {
        UtilityShare getShare();

        UtilityBill getBill();
    }

    @Query("select s as share, l as lease, u as unit, t as tenant, n.invoiceId as invoiceId from UtilityShare s"
            + " join Lease l on l.id = s.leaseId join Unit u on u.id = l.unitId join User t on t.id = l.tenantId"
            + " left join InvoiceLine n on n.id = s.invoiceLineId"
            + " where s.companyId = :companyId and s.utilityBillId in :billIds order by s.id")
    List<ShareRow> findRows(Long companyId, Collection<Long> billIds);

    /** Shares that are not on a bill of the tenant yet. */
    @Query("select s as share, b as bill from UtilityShare s join UtilityBill b on b.id = s.utilityBillId"
            + " where s.companyId = :companyId and s.leaseId = :leaseId and s.invoiceLineId is null order by s.id")
    List<WaitingShare> findWaiting(Long companyId, Long leaseId);

    /** Tenants who already have a share of this kind for this month. */
    @Query("select t.fullName from UtilityShare s join UtilityBill b on b.id = s.utilityBillId"
            + " join Lease l on l.id = s.leaseId join User t on t.id = l.tenantId where s.companyId = :companyId"
            + " and s.leaseId in :leaseIds and b.type = :type and b.period = :period order by s.id")
    List<String> findAlreadyShared(Long companyId, Collection<Long> leaseIds, UtilityType type, LocalDate period);
}
