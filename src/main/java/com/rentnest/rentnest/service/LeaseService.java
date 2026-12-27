package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.lease.EndingLeaseResponse;
import com.rentnest.rentnest.dto.lease.LeaseOptionsResponse;
import com.rentnest.rentnest.dto.lease.LeaseRequest;
import com.rentnest.rentnest.dto.lease.LeaseResponse;
import com.rentnest.rentnest.dto.lease.LeaseSummaryResponse;
import com.rentnest.rentnest.dto.lease.LeaseTerminateRequest;
import com.rentnest.rentnest.entity.enums.LeaseStatus;
import java.util.List;

public interface LeaseService {
    PageResponse<LeaseSummaryResponse> list(LeaseStatus status, int page, int size);

    LeaseResponse get(Long id);

    LeaseOptionsResponse options();

    LeaseResponse create(LeaseRequest request);

    LeaseResponse update(Long id, LeaseRequest request);

    void delete(Long id);

    LeaseResponse activate(Long id);

    LeaseResponse terminate(Long id, LeaseTerminateRequest request);

    /** Leases that end soon and still need a decision. */
    List<EndingLeaseResponse> ending();

    /** Plans to list the unit again when the lease ends, or undoes that plan. */
    LeaseResponse relist(Long id, boolean relist);

    /** Creates the draft of the next lease. */
    LeaseResponse renew(Long id);

    /** Ends every lease whose last day has passed. Running it twice is safe. */
    void endFinished();
}
