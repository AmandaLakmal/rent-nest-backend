package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One room of a condition record. */
@Getter
@Setter
@Entity
@Table(name = "inspection_items")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InspectionItem extends CompanyEntity {
    @Setter(AccessLevel.NONE)
    private Long inspectionId;
    private String room;
    private String conditionNote;
    private int sortOrder;

    public InspectionItem(Inspection inspection) {
        super(inspection.getCompanyId());
        this.inspectionId = inspection.getId();
    }
}
