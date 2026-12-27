package com.rentnest.rentnest.security;

import com.rentnest.rentnest.entity.enums.Role;

/**
 * Which properties a user may work with (spec section 4). Repositories put it in their queries, so lists and
 * single records follow the same rule:
 * admin = whole company, landlord = properties they own, manager = properties assigned to them, others = none.
 */
public record PropertyScope(Long companyId, Long userId, boolean all, boolean owned, boolean managed) {
    public static PropertyScope of(CurrentUser user) {
        return new PropertyScope(user.companyId(), user.id(), user.role() == Role.COMPANY_ADMIN,
                user.role() == Role.LANDLORD, user.role() == Role.PROPERTY_MANAGER);
    }

    /** JPQL condition for a property called {@code p} and a parameter called {@code scope}. */
    public static final String VISIBLE = """
            p.companyId = :#{#scope.companyId} and (:#{#scope.all} = true
              or (:#{#scope.owned} = true and p.landlordId = :#{#scope.userId})
              or (:#{#scope.managed} = true and exists (
                    select 1 from PropertyManager m where m.propertyId = p.id and m.userId = :#{#scope.userId})))
            """;
}
