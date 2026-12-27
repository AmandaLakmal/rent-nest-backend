package com.rentnest.rentnest.dto.utility;

/** A lease that can share a utility bill. */
public record SharingLeaseResponse(Long leaseId, String tenantName, String unitName, int occupants) {
}
