package com.rentnest.rentnest.repository;

import static com.rentnest.rentnest.repository.LeaseRepository.READABLE;
import static com.rentnest.rentnest.security.PropertyScope.VISIBLE;

import com.rentnest.rentnest.entity.Invoice;
import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.security.PropertyScope;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    /** An invoice with the records shown beside it. */
    interface InvoiceRow {
        Invoice getInvoice();

        Lease getLease();

        Unit getUnit();

        Property getBuilding();

        User getTenant();
    }

    String JOINS = " join Lease l on l.id = i.leaseId join Unit u on u.id = l.unitId"
            + " join Property p on p.id = u.propertyId join User t on t.id = l.tenantId where ";
    String FIELDS = "select i as invoice, l as lease, u as unit, p as building, t as tenant from Invoice i";

    /**
     * @param open true for bills still to pay, false for paid bills, null for all
     * @param dueBefore only bills due before this day, or null
     */
    @Query(FIELDS + JOINS + READABLE + " and (:leaseId is null or l.id = :leaseId)"
            + " and (:open is null or (:open = true and i.status <> InvoiceStatus.PAID)"
            + "   or (:open = false and i.status = InvoiceStatus.PAID))"
            + " and (:dueBefore is null or i.dueDate < :dueBefore)")
    Page<InvoiceRow> findReadable(Long leaseId, Boolean open, LocalDate dueBefore, PropertyScope scope,
            Pageable pageable);

    @Query(FIELDS + JOINS + READABLE + " and i.id = :id")
    Optional<InvoiceRow> findReadable(Long id, PropertyScope scope);

    @Query("select i from Invoice i" + JOINS + READABLE + " and i.status <> InvoiceStatus.PAID")
    List<Invoice> findOpen(PropertyScope scope);

    /** Staff only. Bills still to pay. */
    @Query(FIELDS + JOINS + VISIBLE + " and i.status <> InvoiceStatus.PAID"
            + " and (:propertyId is null or p.id = :propertyId)")
    List<InvoiceRow> findOpen(Long propertyId, PropertyScope scope);

    /** Staff only. */
    @Query(FIELDS + JOINS + VISIBLE + " and i.period = :period order by i.dueDate, i.id")
    List<InvoiceRow> findOfMonth(LocalDate period, PropertyScope scope);

    /** Staff only. Paid bills of tenants who live there now, with the day they were finished, the newest first. */
    @Query("select l.id as leaseId, t.id as tenantId, u.id as unitId, t.fullName as tenantName, u.name as unitName,"
            + " p.name as propertyName, i.dueDate as dueDate, max(y.paidOn) as paidOn"
            + " from Invoice i join Payment y on y.invoiceId = i.id and y.status = PaymentStatus.CONFIRMED" + JOINS
            + VISIBLE + " and i.status = InvoiceStatus.PAID and i.period >= :since and exists (select 1 from Lease x"
            + " where x.unitId = u.id and x.tenantId = t.id and x.status = LeaseStatus.ACTIVE)"
            + " group by l.id, t.id, u.id, t.fullName, u.name, p.name, i.id, i.dueDate, i.period"
            + " order by i.period desc, i.id desc")
    List<PaidBill> findPaid(LocalDate since, PropertyScope scope);

    interface PaidBill {
        Long getLeaseId();

        Long getTenantId();

        Long getUnitId();

        String getTenantName();

        String getUnitName();

        String getPropertyName();

        LocalDate getDueDate();

        LocalDate getPaidOn();
    }

    /** Emails only, which have no logged-in user. */
    @Query(FIELDS + JOINS + "i.id = :id and i.companyId = :companyId")
    Optional<InvoiceRow> findStored(Long id, Long companyId);

    /** Locks the invoice, so its balance cannot change while a payment is checked. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id and i.companyId = :companyId")
    Optional<Invoice> findForChange(Long id, Long companyId);

    /** The newest invoice of a lease, locked. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.companyId = :companyId and i.leaseId = :leaseId and i.period = ("
            + "select max(j.period) from Invoice j where j.leaseId = :leaseId)")
    Optional<Invoice> findNewest(Long companyId, Long leaseId);

    /** Scheduled job only: unpaid invoices of every company that are due between these days. */
    @Query("select i.id as id, i.companyId as companyId, l.tenantId as tenantId, i.dueDate as dueDate from Invoice i"
            + " join Lease l on l.id = i.leaseId"
            + " where i.status <> InvoiceStatus.PAID and i.dueDate between :from and :to" + CompanyRepository.ON
            + "order by i.id")
    List<DueInvoice> findDue(LocalDate from, LocalDate to);

    interface DueInvoice {
        Long getId();

        Long getCompanyId();

        Long getTenantId();

        LocalDate getDueDate();
    }

    boolean existsByLeaseIdAndPeriod(Long leaseId, LocalDate period);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.companyId = :companyId and i.leaseId = :leaseId and i.period >= :period")
    List<Invoice> findFrom(Long companyId, Long leaseId, LocalDate period);

    /** Scheduled job only: overdue invoices of every company whose lease has a late fee that is not added yet. */
    @Query("select i.id as id, i.companyId as companyId from Invoice i join Lease l on l.id = i.leaseId"
            + " where i.status <> InvoiceStatus.PAID and i.dueDate < :today and l.lateFee > 0 and not exists ("
            + " select 1 from InvoiceLine n where n.invoiceId = i.id and n.type = InvoiceLineType.LATE_FEE)" + CompanyRepository.ON)
    List<OverdueInvoice> findOverdue(LocalDate today);

    interface OverdueInvoice {
        Long getId();

        Long getCompanyId();
    }
}
