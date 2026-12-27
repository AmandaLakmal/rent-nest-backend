package com.rentnest.rentnest.repository;

import static com.rentnest.rentnest.security.PropertyScope.VISIBLE;
import static com.rentnest.rentnest.repository.LeaseRepository.READABLE;

import com.rentnest.rentnest.entity.Invoice;
import com.rentnest.rentnest.entity.Payment;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.PaymentStatus;
import com.rentnest.rentnest.security.PropertyScope;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    interface PaymentRow {
        Payment getPayment();

        Invoice getInvoice();

        Unit getUnit();

        Property getBuilding();

        User getTenant();
    }

    String FIELDS = "select y as payment, i as invoice, u as unit, p as building, t as tenant from Payment y"
            + " join Invoice i on i.id = y.invoiceId";
    /** An online payment that was started but not finished is not shown in lists. */
    String FINISHED = " and not (y.method = PaymentMethod.PAYHERE and y.status = PaymentStatus.PENDING) ";

    @Query(FIELDS + InvoiceRepository.JOINS + READABLE + FINISHED + " and (:status is null or y.status = :status)")
    Page<PaymentRow> findReadable(PaymentStatus status, PropertyScope scope, Pageable pageable);

    @Query(FIELDS + InvoiceRepository.JOINS + READABLE + " and y.id = :id")
    Optional<PaymentRow> findReadable(Long id, PropertyScope scope);

    /** Emails only, which have no logged-in user. */
    @Query(FIELDS + InvoiceRepository.JOINS + "y.id = :id and y.companyId = :companyId")
    Optional<PaymentRow> findStored(Long id, Long companyId);

    /** Staff only. */
    @Query("select count(y) > 0 from Payment y join Invoice i on i.id = y.invoiceId" + InvoiceRepository.JOINS
            + "y.id = :id and " + VISIBLE)
    boolean isManaged(Long id, PropertyScope scope);

    /** Locks the payment, so two clicks count once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select y from Payment y where y.id = :id and y.companyId = :companyId")
    Optional<Payment> findForChange(Long id, Long companyId);

    /** PayHere notices only. They have no logged-in user, so the company comes from this record. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select y from Payment y where y.providerReference = :reference and y.method = PaymentMethod.PAYHERE")
    Optional<Payment> findForNotice(String reference);

    /** Confirmed payments by the day they were paid, for each property and month. */
    @Query("select p.id as propertyId, p.name as propertyName, year(y.paidOn) as year, month(y.paidOn) as month,"
            + " sum(y.amount) as amount from Payment y join Invoice i on i.id = y.invoiceId" + InvoiceRepository.JOINS
            + VISIBLE + " and y.status = PaymentStatus.CONFIRMED and y.paidOn between :from and :to"
            + " and (:propertyId is null or p.id = :propertyId)"
            + " group by p.id, p.name, year(y.paidOn), month(y.paidOn)")
    List<IncomeRow> sumIncome(LocalDate from, LocalDate to, Long propertyId, PropertyScope scope);

    interface IncomeRow {
        Long getPropertyId();

        String getPropertyName();

        int getYear();

        int getMonth();

        BigDecimal getAmount();
    }

    /** Use only with invoices that were already checked. */
    List<Payment> findByInvoiceIdInOrderById(Collection<Long> invoiceIds);
}
