package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.property.PropertyManagersRequest;
import com.rentnest.rentnest.dto.property.PropertyPeopleResponse;
import com.rentnest.rentnest.dto.property.PropertyRequest;
import com.rentnest.rentnest.dto.property.PropertyResponse;
import com.rentnest.rentnest.dto.property.PropertySummaryResponse;

public interface PropertyService {
    PageResponse<PropertySummaryResponse> list(int page, int size);

    PropertyResponse get(Long id);

    PropertyResponse create(PropertyRequest request);

    PropertyResponse update(Long id, PropertyRequest request);

    /** Hides the property and its units. Nothing is deleted. */
    void archive(Long id);

    PropertyResponse setManagers(Long id, PropertyManagersRequest request);

    PropertyPeopleResponse people();
}
