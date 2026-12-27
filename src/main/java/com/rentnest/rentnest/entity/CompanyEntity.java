package com.rentnest.rentnest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Base for every private table. The company is set once and cannot change. */
@Getter
@MappedSuperclass
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class CompanyEntity extends BaseEntity {
    @Column(nullable = false, updatable = false)
    private Long companyId;

    protected CompanyEntity(Long companyId) {
        this.companyId = companyId;
    }
}
