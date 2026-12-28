package com.rentnest.rentnest.dto.property;

import com.rentnest.rentnest.entity.enums.District;
import java.util.List;

public record PropertyResponse(Long id, String name, String address, String area, District district,
        PersonResponse landlord, List<PersonResponse> managers, List<UnitResponse> units) {
}
