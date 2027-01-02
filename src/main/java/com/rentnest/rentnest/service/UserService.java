package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.user.InviteResponse;
import com.rentnest.rentnest.dto.user.UserCreateRequest;
import com.rentnest.rentnest.dto.user.UserResponse;
import com.rentnest.rentnest.dto.user.UserUpdateRequest;
import com.rentnest.rentnest.entity.enums.InviteMethod;

public interface UserService {
    PageResponse<UserResponse> list(int page, int size);

    InviteResponse create(UserCreateRequest request);

    UserResponse update(Long id, UserUpdateRequest request);

    InviteResponse resendInvite(Long id, InviteMethod sendBy);
}
