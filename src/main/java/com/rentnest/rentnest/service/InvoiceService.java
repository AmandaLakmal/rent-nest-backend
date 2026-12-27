package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.payment.InvoiceFilter;
import com.rentnest.rentnest.dto.payment.InvoiceResponse;
import com.rentnest.rentnest.dto.payment.InvoiceSummaryResponse;
import com.rentnest.rentnest.dto.payment.OwedResponse;

public interface InvoiceService {
    PageResponse<InvoiceSummaryResponse> list(InvoiceFilter filter, Long leaseId, int page, int size);

    InvoiceResponse get(Long id);

    OwedResponse owed();
}
