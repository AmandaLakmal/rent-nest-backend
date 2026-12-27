package com.rentnest.rentnest.dto.lease;

import com.rentnest.rentnest.dto.property.PersonResponse;
import com.rentnest.rentnest.entity.enums.UnitStatus;
import java.math.BigDecimal;
import java.util.List;

public record LeaseOptionsResponse(List<UnitOption> units, List<PersonResponse> tenants) {
    public record UnitOption(Long id, String name, String propertyName, BigDecimal monthlyRent, UnitStatus status) {
    }
}
