package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "inspection_photos")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InspectionPhoto extends CompanyEntity {
    private Long itemId;
    private Long fileId;

    public InspectionPhoto(InspectionItem item, Long fileId) {
        super(item.getCompanyId());
        this.itemId = item.getId();
        this.fileId = fileId;
    }
}
