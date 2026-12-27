package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "deposit_deductions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DepositDeduction extends CompanyEntity {
    private Long leaseId;
    private BigDecimal amount;
    private String reason;
    private Long fileId;
    private Long createdBy;

    public DepositDeduction(Lease lease, BigDecimal amount, String reason, Long fileId, Long createdBy) {
        super(lease.getCompanyId());
        this.leaseId = lease.getId();
        this.amount = amount;
        this.reason = reason;
        this.fileId = fileId;
        this.createdBy = createdBy;
    }
}
