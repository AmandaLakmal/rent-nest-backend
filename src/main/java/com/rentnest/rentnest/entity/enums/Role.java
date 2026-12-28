package com.rentnest.rentnest.entity.enums;

public enum Role {
    /** Runs RentNest itself. No company can give this role to anybody. */
    SYSTEM_OWNER,
    COMPANY_ADMIN, PROPERTY_MANAGER, LANDLORD, TENANT, WORKER
}
