package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.owner.OwnerCompanyResponse;
import com.rentnest.rentnest.dto.owner.OwnerSummaryResponse;

/** The only service that works across companies for a logged-in user. It gives names and counts, never records. */
public interface OwnerService {
    /** Creates the system owner if there is none. Returns false, and changes nothing, if there is one. */
    boolean createOwner(String email, String password);

    OwnerSummaryResponse summary();

    PageResponse<OwnerCompanyResponse> companies(int page, int size);

    void changeAccess(Long companyId, boolean on);
}
