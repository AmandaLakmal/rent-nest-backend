package com.rentnest.rentnest.dto.repair;

import com.rentnest.rentnest.dto.property.PersonResponse;
import java.util.List;

public record RepairOptionsResponse(List<RepairUnit> units, List<PersonResponse> workers) {
    public record RepairUnit(Long id, String name, String propertyName) {
    }
}
