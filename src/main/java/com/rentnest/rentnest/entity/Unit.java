package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.UnitFeature;
import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.entity.enums.UnitType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;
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
    private boolean furnished;
    private boolean parking;
    private boolean airConditioning;
    private boolean hotWater;
    private boolean petsAllowed;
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

    public Set<UnitFeature> getFeatures() {
        Set<UnitFeature> features = EnumSet.noneOf(UnitFeature.class);
        if (furnished) features.add(UnitFeature.FURNISHED);
        if (parking) features.add(UnitFeature.PARKING);
        if (airConditioning) features.add(UnitFeature.AIR_CONDITIONING);
        if (hotWater) features.add(UnitFeature.HOT_WATER);
        if (petsAllowed) features.add(UnitFeature.PETS_ALLOWED);
        return features;
    }

    /** Replaces all the features. */
    public void setFeatures(Set<UnitFeature> features) {
        furnished = features.contains(UnitFeature.FURNISHED);
        parking = features.contains(UnitFeature.PARKING);
        airConditioning = features.contains(UnitFeature.AIR_CONDITIONING);
        hotWater = features.contains(UnitFeature.HOT_WATER);
        petsAllowed = features.contains(UnitFeature.PETS_ALLOWED);
    }
}
