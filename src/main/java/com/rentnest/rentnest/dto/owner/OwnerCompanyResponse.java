package com.rentnest.rentnest.dto.owner;

import java.time.Instant;

/** For the system owner. Never add anything about a person, an address, a lease or a payment. */
public record OwnerCompanyResponse(Long id, String name, String subdomain, Instant joinedAt, Instant switchedOffAt,
        long users, long units, long available) {
}
