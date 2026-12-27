package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "unit_photos")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UnitPhoto extends CompanyEntity {
    private Long unitId;
    private Long fileId;
    private int sortOrder;

    public UnitPhoto(Unit unit, Long fileId, int sortOrder) {
        super(unit.getCompanyId());
        this.unitId = unit.getId();
        this.fileId = fileId;
        this.sortOrder = sortOrder;
    }
}
