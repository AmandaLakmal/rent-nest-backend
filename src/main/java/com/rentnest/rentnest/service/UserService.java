package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.user.UserCreateRequest;
import com.rentnest.rentnest.dto.user.UserResponse;
import com.rentnest.rentnest.dto.user.UserUpdateRequest;

public interface UserService {
    PageResponse<UserResponse> list(int page, int size);

    UserResponse create(UserCreateRequest request);

    UserResponse update(Long id, UserUpdateRequest request);

    void resendInvite(Long id);
}
