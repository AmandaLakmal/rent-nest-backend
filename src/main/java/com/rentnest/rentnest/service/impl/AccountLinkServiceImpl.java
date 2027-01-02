package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.config.AppProperties;
import com.rentnest.rentnest.entity.Company;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.UserToken;
import com.rentnest.rentnest.entity.enums.TokenType;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.integration.mail.AccountLinkCreated;
import com.rentnest.rentnest.repository.CompanyRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.repository.UserTokenRepository;
import com.rentnest.rentnest.service.AccountLinkService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountLinkServiceImpl implements AccountLinkService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final ApplicationEventPublisher events;
    private final AppProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public void send(User user, TokenType type) {
        String token = newToken(user, type);
        Company company = companyRepository.getReferenceById(user.getCompanyId());
        events.publishEvent(
                new AccountLinkCreated(user.getEmail(), user.getFullName(), company.getName(), type, token));
    }

    @Override
    @Transactional
    public String create(User user, TokenType type) {
        return properties.accountLink(type, newToken(user, type));
    }

    private String newToken(User user, TokenType type) {
        Instant now = clock.instant();
        tokenRepository.cancelUnused(user.getId(), type, now);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokenRepository.save(new UserToken(user, type, sha256(token), now.plus(type.getLifetime())));
        return token;
    }

    @Override
    @Transactional(readOnly = true)
    public User find(String token, TokenType type) {
        return userOf(working(tokenRepository.findByTokenHashAndType(sha256(token), type), clock.instant()));
    }

    @Override
    @Transactional
    public User use(String token, TokenType type) {
        Instant now = clock.instant();
        UserToken found = working(tokenRepository.findForUse(sha256(token), type), now);
        User user = userOf(found);
        found.setUsedAt(now);
        return user;
    }

    private static UserToken working(Optional<UserToken> token, Instant now) {
        return token.filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(now))
                .orElseThrow(AccountLinkServiceImpl::badLink);
    }

    private User userOf(UserToken token) {
        return userRepository.findWorking(token.getUserId(), token.getCompanyId())
                .orElseThrow(AccountLinkServiceImpl::badLink);
    }

    private static BusinessRuleException badLink() {
        return new BusinessRuleException("This link has expired or was already used. Please ask for a new one");
    }

    private static String sha256(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
