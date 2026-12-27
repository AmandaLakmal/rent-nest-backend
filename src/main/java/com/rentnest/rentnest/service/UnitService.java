package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.property.UnitRequest;
import com.rentnest.rentnest.dto.property.UnitResponse;

public interface UnitService {
    UnitResponse get(Long id);

    UnitResponse create(Long propertyId, UnitRequest request);

    UnitResponse update(Long id, UnitRequest request);

    void archive(Long id);
}
