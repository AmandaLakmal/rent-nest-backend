package com.rentnest.rentnest.mapper;

import com.rentnest.rentnest.dto.auth.CurrentUserResponse;
import com.rentnest.rentnest.dto.user.UserResponse;
import com.rentnest.rentnest.entity.Company;
import com.rentnest.rentnest.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {
    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(), user.getRole(),
                user.getStatus());
    }

    public CurrentUserResponse toCurrentUser(User user, Company company) {
        return new CurrentUserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole(),
                company.getName(), company.getSubdomain());
    }
}
