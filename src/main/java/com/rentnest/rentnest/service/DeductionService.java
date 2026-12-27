package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.lease.DeductionRequest;
import com.rentnest.rentnest.dto.lease.DepositResponse;

/** What is taken from the deposit, and what is left to give back. */
public interface DeductionService {
    DepositResponse get(Long leaseId);

    DepositResponse add(Long leaseId, DeductionRequest request);

    void remove(Long id);
}
