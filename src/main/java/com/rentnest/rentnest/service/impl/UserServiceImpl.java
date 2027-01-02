package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.user.InviteResponse;
import com.rentnest.rentnest.dto.user.UserCreateRequest;
import com.rentnest.rentnest.dto.user.UserResponse;
import com.rentnest.rentnest.dto.user.UserUpdateRequest;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.InviteMethod;
import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.entity.enums.TokenType;
import com.rentnest.rentnest.entity.enums.UserStatus;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.UserMapper;
import com.rentnest.rentnest.repository.CompanyRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.RateLimiter;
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
    private static final int INVITES_PER_COMPANY = 30;

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final AccountLinkService accountLinkService;
    private final CurrentUserProvider currentUser;
    private final UserMapper userMapper;
    private final RateLimiter rateLimiter;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(int page, int size) {
        return PageResponse.of(userRepository.findByCompanyId(currentUser.get().companyId(),
                PageResponse.request(page, size, Sort.by("fullName", "id"))), userMapper::toResponse);
    }

    @Override
    @Transactional
    public InviteResponse create(UserCreateRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new InvalidFieldException("email", "This email already has a RentNest account");
        }
        checkRole(request.role());
        User user = userRepository.save(new User(currentUser.get().companyId(), request.fullName().trim(), email,
                emptyToNull(request.phone()), request.role()));
        return invite(user, request.sendBy());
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
    public InviteResponse resendInvite(Long id, InviteMethod sendBy) {
        User user = find(id, currentUser.get());
        if (user.getStatus() != UserStatus.INVITED) {
            throw new BusinessRuleException("Only a user who has not joined yet can be invited again");
        }
        return invite(user, sendBy);
    }

    private InviteResponse invite(User user, InviteMethod sendBy) {
        // Otherwise a fake company could use RentNest to send unwanted email.
        rateLimiter.check("invite|" + user.getCompanyId(), INVITES_PER_COMPANY);
        if (sendBy == InviteMethod.EMAIL) {
            accountLinkService.send(user, TokenType.INVITE);
            return new InviteResponse(userMapper.toResponse(user), null);
        }
        String number = WhatsAppInvite.number(user.getPhone());
        String company = companyRepository.findById(user.getCompanyId()).orElseThrow().getName();
        String link = accountLinkService.create(user, TokenType.INVITE);
        return new InviteResponse(userMapper.toResponse(user),
                WhatsAppInvite.url(number, user.getFullName(), company, user.getEmail(), link));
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
