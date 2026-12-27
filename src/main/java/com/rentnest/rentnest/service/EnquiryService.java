package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.enquiry.EnquiryRequest;
import com.rentnest.rentnest.dto.enquiry.EnquiryResponse;
import com.rentnest.rentnest.entity.enums.EnquiryStatus;

public interface EnquiryService {
    /** From a visitor who is not logged in. */
    void send(Long unitId, EnquiryRequest request);

    PageResponse<EnquiryResponse> list(EnquiryStatus status, int page, int size);

    EnquiryResponse changeStatus(Long id, EnquiryStatus status);
}
