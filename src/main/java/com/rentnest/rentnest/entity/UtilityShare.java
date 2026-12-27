package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Entity
@Table(name = "utility_shares")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UtilityShare extends CompanyEntity {
    private Long utilityBillId;
    private Long leaseId;
    private BigDecimal percentage;
    private BigDecimal amount;
    /** Empty until the share is on a bill of the tenant. */
    @Setter
    private Long invoiceLineId;

    public UtilityShare(UtilityBill bill, Long leaseId, BigDecimal percentage, BigDecimal amount) {
        super(bill.getCompanyId());
        this.utilityBillId = bill.getId();
        this.leaseId = leaseId;
        this.percentage = percentage;
        this.amount = amount;
    }
}
