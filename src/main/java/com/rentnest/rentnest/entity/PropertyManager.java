package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Gives a manager access to one property. */
@Getter
@Entity
@Table(name = "property_managers")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PropertyManager extends CompanyEntity {
    private Long propertyId;
    private Long userId;

    public PropertyManager(Property property, Long userId) {
        super(property.getCompanyId());
        this.propertyId = property.getId();
        this.userId = userId;
    }
}
