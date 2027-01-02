package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.DepositMethod;
import com.rentnest.rentnest.entity.enums.LeaseStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "leases")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Lease extends CompanyEntity {
    private Long unitId;
    private Long tenantId;
    private LocalDate startDate;
    /** The last day of the lease. */
    private LocalDate endDate;
    private BigDecimal rent;
    private BigDecimal deposit;
    /** Empty until staff say that the deposit has arrived. */
    private LocalDate depositReceivedOn;
    @Enumerated(EnumType.STRING)
    private DepositMethod depositMethod;
    private int dueDay;
    private BigDecimal lateFee;
    private int lateGraceDays;
    private int occupants;
    @Enumerated(EnumType.STRING)
    private LeaseStatus status = LeaseStatus.DRAFT;
    /** Set when staff end the lease early. The status changes after the last day. */
    private String terminationReason;
    private Long renewedFromId;
    /** The first month that is billed. Set when the lease is activated. */
    private LocalDate billingFrom;
    /** Staff plan to list the unit again when this lease ends. */
    private boolean relist;

    public Lease(Unit unit) {
        super(unit.getCompanyId());
        this.unitId = unit.getId();
    }

    public boolean isDraft() {
        return status == LeaseStatus.DRAFT;
    }
}
