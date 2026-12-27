package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.utility.SharingLeaseResponse;
import com.rentnest.rentnest.dto.utility.UtilityBillRequest;
import com.rentnest.rentnest.dto.utility.UtilityBillResponse;
import java.time.LocalDate;
import java.util.List;

public interface UtilityService {
    PageResponse<UtilityBillResponse> list(int page, int size);

    /** Leases of the property that were running in that month. */
    List<SharingLeaseResponse> options(Long propertyId, LocalDate period);

    /** Works out the shares without saving anything. */
    List<UtilityBillResponse.Share> preview(UtilityBillRequest request);

    UtilityBillResponse create(UtilityBillRequest request);

    void delete(Long id);
}
