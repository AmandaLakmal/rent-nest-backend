package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.InspectionType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The condition of a unit when the tenant moves in or out. */
@Getter
@Setter
@Entity
@Table(name = "inspections")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Inspection extends CompanyEntity {
    @Setter(AccessLevel.NONE)
    private Long leaseId;
    @Setter(AccessLevel.NONE)
    @Enumerated(EnumType.STRING)
    private InspectionType type;
    private Instant acknowledgedAt;
    private String tenantComment;
    @Setter(AccessLevel.NONE)
    private Long createdBy;

    public Inspection(Lease lease, InspectionType type, Long createdBy) {
        super(lease.getCompanyId());
        this.leaseId = lease.getId();
        this.type = type;
        this.createdBy = createdBy;
    }
}
