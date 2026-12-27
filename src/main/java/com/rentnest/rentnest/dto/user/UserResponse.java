package com.rentnest.rentnest.dto.user;

import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.entity.enums.UserStatus;

public record UserResponse(Long id, String fullName, String email, String phone, Role role, UserStatus status) {
}
