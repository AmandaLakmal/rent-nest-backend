package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.listing.ListingAreaResponse;
import com.rentnest.rentnest.dto.listing.ListingResponse;
import com.rentnest.rentnest.dto.listing.ListingSearch;
import java.util.List;

/** Available units of every company, for visitors who are not logged in. */
public interface ListingService {
    PageResponse<ListingResponse> search(ListingSearch search, int page, int size);

    ListingResponse get(Long id);

    /** Areas that have something to rent now. */
    List<ListingAreaResponse> areas();
}
