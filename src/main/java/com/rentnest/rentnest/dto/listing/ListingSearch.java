package com.rentnest.rentnest.dto.listing;

import com.rentnest.rentnest.entity.enums.District;
import com.rentnest.rentnest.entity.enums.ListingSort;
import com.rentnest.rentnest.entity.enums.UnitFeature;
import com.rentnest.rentnest.entity.enums.UnitType;
import java.math.BigDecimal;
import java.util.Set;

/** What a visitor is looking for. An empty value means "any". A home must have every chosen feature. */
public record ListingSearch(District district, String area, UnitType type, BigDecimal minRent, BigDecimal maxRent,
        Integer minBedrooms, Integer minBathrooms, Integer minSize, Integer maxSize, Set<UnitFeature> features,
        Boolean photos, ListingSort sort) {
    public ListingSearch {
        area = area == null || area.isBlank() ? null : area.trim();
        features = features == null ? Set.of() : features;
        photos = Boolean.TRUE.equals(photos);
        sort = sort == null ? ListingSort.NEWEST : sort;
    }

    public boolean furnished() {
        return features.contains(UnitFeature.FURNISHED);
    }

    public boolean parking() {
        return features.contains(UnitFeature.PARKING);
    }

    public boolean airConditioning() {
        return features.contains(UnitFeature.AIR_CONDITIONING);
    }

    public boolean hotWater() {
        return features.contains(UnitFeature.HOT_WATER);
    }

    public boolean petsAllowed() {
        return features.contains(UnitFeature.PETS_ALLOWED);
    }
}
