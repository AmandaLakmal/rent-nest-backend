package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.user.InviteRequest;
import com.rentnest.rentnest.dto.user.InviteResponse;
import com.rentnest.rentnest.dto.user.UserCreateRequest;
import com.rentnest.rentnest.dto.user.UserResponse;
import com.rentnest.rentnest.dto.user.UserUpdateRequest;
import com.rentnest.rentnest.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('COMPANY_ADMIN')")
public class UserController {
    private final UserService userService;

    @GetMapping
    public PageResponse<UserResponse> list(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return userService.list(page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InviteResponse create(@Valid @RequestBody UserCreateRequest body) {
        return userService.create(body);
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest body) {
        return userService.update(id, body);
    }

    @PostMapping("/{id}/invite")
    public InviteResponse resendInvite(@PathVariable Long id, @Valid @RequestBody InviteRequest body) {
        return userService.resendInvite(id, body.sendBy());
    }
}
