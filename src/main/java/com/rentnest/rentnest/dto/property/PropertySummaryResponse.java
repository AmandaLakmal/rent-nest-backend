package com.rentnest.rentnest.dto.property;

import com.rentnest.rentnest.entity.enums.District;

public record PropertySummaryResponse(Long id, String name, String address, String area, District district,
        long units, long available, long occupied) {
}
