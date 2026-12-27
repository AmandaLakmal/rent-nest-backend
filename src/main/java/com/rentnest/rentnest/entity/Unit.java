package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.entity.enums.UnitType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "units")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Unit extends CompanyEntity {
    @Setter(AccessLevel.NONE)
    private Long propertyId;

    private String name;

    @Enumerated(EnumType.STRING)
    private UnitType type;

    private int bedrooms;
    private int bathrooms;
    private Integer floorArea;
    private BigDecimal monthlyRent;

    @Enumerated(EnumType.STRING)
    private UnitStatus status;

    private String listingTitle;
    private String description;
    private boolean archived;

    public Unit(Property property) {
        super(property.getCompanyId());
        this.propertyId = property.getId();
    }
}
