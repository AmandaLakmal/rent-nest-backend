package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.listing.ListingAreaResponse;
import com.rentnest.rentnest.dto.listing.ListingResponse;
import com.rentnest.rentnest.entity.enums.District;
import com.rentnest.rentnest.entity.enums.UnitType;
import java.math.BigDecimal;
import java.util.List;

/** Available units of every company, for visitors who are not logged in. */
public interface ListingService {
    PageResponse<ListingResponse> search(District district, String area, UnitType type, BigDecimal maxRent, int page,
            int size);

    ListingResponse get(Long id);

    /** Areas that have something to rent now. */
    List<ListingAreaResponse> areas();
}
