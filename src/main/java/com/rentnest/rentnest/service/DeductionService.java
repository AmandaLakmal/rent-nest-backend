package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.lease.DeductionRequest;
import com.rentnest.rentnest.dto.lease.DepositReceivedRequest;
import com.rentnest.rentnest.dto.lease.DepositResponse;

/** If the deposit has arrived, what is taken from it, and what is left to give back. */
public interface DeductionService {
    DepositResponse get(Long leaseId);

    DepositResponse markReceived(Long leaseId, DepositReceivedRequest request);

    /** For a mistake. Does nothing when the deposit is not marked as received. */
    DepositResponse undoReceived(Long leaseId);

    DepositResponse add(Long leaseId, DeductionRequest request);

    void remove(Long id);
}
