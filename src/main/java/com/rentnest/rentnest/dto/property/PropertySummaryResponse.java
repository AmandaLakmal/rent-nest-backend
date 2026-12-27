package com.rentnest.rentnest.dto.property;

public record PropertySummaryResponse(Long id, String name, String address, String area, long units, long available,
        long occupied) {
}
