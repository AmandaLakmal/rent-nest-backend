package com.rentnest.rentnest.dto.property;

import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.entity.enums.UnitType;
import java.math.BigDecimal;
import java.util.List;

public record UnitResponse(Long id, Long propertyId, String name, UnitType type, int bedrooms, int bathrooms,
        Integer floorArea, BigDecimal monthlyRent, UnitStatus status, String listingTitle, String description,
        List<PhotoResponse> photos) {
}
