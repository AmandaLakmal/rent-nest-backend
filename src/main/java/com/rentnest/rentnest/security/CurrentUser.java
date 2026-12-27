package com.rentnest.rentnest.security;

import com.rentnest.rentnest.entity.Company;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.Role;
import java.io.Serializable;

/** The logged-in user, kept in the session. */
public record CurrentUser(Long id, Long companyId, String subdomain, Role role, int sessionVersion)
        implements Serializable {
    public static CurrentUser of(User user, Company company) {
        return new CurrentUser(user.getId(), company.getId(), company.getSubdomain(), user.getRole(),
                user.getSessionVersion());
    }

    public CurrentUser withRole(Role newRole) {
        return new CurrentUser(id, companyId, subdomain, newRole, sessionVersion);
    }
}
