package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.auth.AccountLinkRequest;
import com.rentnest.rentnest.dto.auth.AccountLinkResponse;
import com.rentnest.rentnest.dto.auth.CurrentUserResponse;
import com.rentnest.rentnest.dto.auth.LoginRequest;
import com.rentnest.rentnest.dto.auth.NewPasswordRequest;
import com.rentnest.rentnest.entity.Company;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.TokenType;
import com.rentnest.rentnest.entity.enums.UserStatus;
import com.rentnest.rentnest.exception.LoginFailedException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.UserMapper;
import com.rentnest.rentnest.repository.CompanyRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.RateLimiter;
import com.rentnest.rentnest.service.AccountLinkService;
import com.rentnest.rentnest.service.AuthService;
import com.rentnest.rentnest.service.PasswordService;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private static final int LOGIN_ATTEMPTS_PER_EMAIL = 10;
    private static final int RESETS_PER_EMAIL = 5;

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final AccountLinkService accountLinkService;
    private final PasswordService passwordService;
    private final RateLimiter rateLimiter;
    private final UserMapper userMapper;

    @Override
    @Transactional(readOnly = true)
    public CurrentUser login(LoginRequest request) {
        String email = normal(request.email());
        String attemptsKey = "login|" + email;
        rateLimiter.check(attemptsKey, LOGIN_ATTEMPTS_PER_EMAIL);

        Optional<User> found = userRepository.findByEmail(email);
        boolean passwordCorrect = passwordService.matches(
                request.password(), found.map(User::getPasswordHash).orElse(null));
        User user = found.filter(u -> passwordCorrect && u.isActive()).orElseThrow(LoginFailedException::new);

        rateLimiter.reset(attemptsKey);
        Company company = companyOf(user);
        if (!company.isOn()) {
            throw new LoginFailedException("This company is switched off. Please contact RentNest");
        }
        return CurrentUser.of(user, company);
    }

    @Override
    @Transactional(readOnly = true)
    public CurrentUserResponse me(CurrentUser current) {
        User user = userRepository.findByIdAndCompanyId(current.id(), current.companyId())
                .orElseThrow(() -> new NotFoundException("User not found"));
        return userMapper.toCurrentUser(user, companyOf(user));
    }

    @Override
    @Transactional(readOnly = true)
    public AccountLinkResponse findLink(AccountLinkRequest request) {
        return new AccountLinkResponse(accountLinkService.find(request.token(), request.type()).getEmail());
    }

    @Override
    @Transactional
    public CurrentUser acceptInvite(NewPasswordRequest request) {
        User user = accountLinkService.use(request.token(), TokenType.INVITE);
        user.changePassword(passwordService.hash(request.password()));
        return CurrentUser.of(user, companyOf(user));
    }

    @Override
    @Transactional
    public void forgotPassword(String email) {
        // Counted for every address, so the answer does not show who has an account.
        rateLimiter.check("forgot|" + normal(email), RESETS_PER_EMAIL);
        userRepository.findByEmail(normal(email))
                .filter(user -> user.getStatus() == UserStatus.ACTIVE && companyOf(user).isOn())
                .ifPresent(user -> accountLinkService.send(user, TokenType.PASSWORD_RESET));
    }

    @Override
    @Transactional
    public void resetPassword(NewPasswordRequest request) {
        User user = accountLinkService.use(request.token(), TokenType.PASSWORD_RESET);
        user.changePassword(passwordService.hash(request.password()));
    }

    private Company companyOf(User user) {
        return companyRepository.findById(user.getCompanyId()).orElseThrow();
    }

    private static String normal(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
