package com.rentnest.rentnest.dto.listing;

import com.rentnest.rentnest.entity.enums.District;
import com.rentnest.rentnest.entity.enums.UnitType;
import java.math.BigDecimal;
import java.util.List;

/** Everything here is public. Never add the address, unit name, landlord or tenant. */
public record ListingResponse(Long id, String title, UnitType type, String area, District district, int bedrooms,
        int bathrooms, Integer floorArea, BigDecimal monthlyRent, String description, String companyName, List<String> photos) {
}
