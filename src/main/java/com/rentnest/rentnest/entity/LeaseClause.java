package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "lease_clauses")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LeaseClause extends CompanyEntity {
    private Long leaseId;
    private int clauseNumber;
    private String text;

    public LeaseClause(Lease lease, int clauseNumber, String text) {
        super(lease.getCompanyId());
        this.leaseId = lease.getId();
        this.clauseNumber = clauseNumber;
        this.text = text;
    }
}
