package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.InvoiceStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "invoices")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Invoice extends CompanyEntity {
    @Setter(AccessLevel.NONE)
    private Long leaseId;
    /** The first day of the month. */
    @Setter(AccessLevel.NONE)
    private LocalDate period;
    @Setter(AccessLevel.NONE)
    private LocalDate dueDate;
    @Enumerated(EnumType.STRING)
    private InvoiceStatus status = InvoiceStatus.UNPAID;

    public Invoice(Lease lease, LocalDate period, LocalDate dueDate) {
        super(lease.getCompanyId());
        this.leaseId = lease.getId();
        this.period = period;
        this.dueDate = dueDate;
    }
}
