package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.user.UserCreateRequest;
import com.rentnest.rentnest.dto.user.UserResponse;
import com.rentnest.rentnest.dto.user.UserUpdateRequest;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.entity.enums.TokenType;
import com.rentnest.rentnest.entity.enums.UserStatus;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.UserMapper;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.service.AccountLinkService;
import com.rentnest.rentnest.service.UserService;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final AccountLinkService accountLinkService;
    private final CurrentUserProvider currentUser;
    private final UserMapper userMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(int page, int size) {
        return PageResponse.of(userRepository.findByCompanyId(currentUser.get().companyId(),
                PageResponse.request(page, size, Sort.by("fullName", "id"))), userMapper::toResponse);
    }

    @Override
    @Transactional
    public UserResponse create(UserCreateRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new InvalidFieldException("email", "This email already has a RentNest account");
        }
        checkRole(request.role());
        User user = userRepository.save(new User(currentUser.get().companyId(), request.fullName().trim(), email,
                emptyToNull(request.phone()), request.role()));
        accountLinkService.send(user, TokenType.INVITE);
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request) {
        CurrentUser admin = currentUser.get();
        User user = find(id, admin);
        // Otherwise a company could be left with nobody who can manage it.
        if (id.equals(admin.id()) && (!request.active() || request.role() != user.getRole())) {
            throw new BusinessRuleException("You cannot deactivate yourself or change your own role");
        }
        checkRole(request.role());
        user.setFullName(request.fullName().trim());
        user.setPhone(emptyToNull(request.phone()));
        user.setRole(request.role());
        user.setActive(request.active());
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional
    public void resendInvite(Long id) {
        User user = find(id, currentUser.get());
        if (user.getStatus() != UserStatus.INVITED) {
            throw new BusinessRuleException("Only a user who has not joined yet can be invited again");
        }
        accountLinkService.send(user, TokenType.INVITE);
    }

    private User find(Long id, CurrentUser admin) {
        return userRepository.findByIdAndCompanyId(id, admin.companyId())
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    /** Without this, a company admin could take over the whole system. */
    private static void checkRole(Role role) {
        if (role == Role.SYSTEM_OWNER) {
            throw new InvalidFieldException("role", "Choose a role from the list");
        }
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
