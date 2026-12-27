package com.rentnest.rentnest.dto.auth;

import com.rentnest.rentnest.entity.enums.Role;

public record CurrentUserResponse(Long id, String fullName, String email, Role role, String companyName, String subdomain) {
}
