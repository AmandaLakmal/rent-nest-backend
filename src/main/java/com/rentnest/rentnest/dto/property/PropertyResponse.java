package com.rentnest.rentnest.dto.property;

import java.util.List;

public record PropertyResponse(Long id, String name, String address, String area, PersonResponse landlord,
        List<PersonResponse> managers, List<UnitResponse> units) {
}
