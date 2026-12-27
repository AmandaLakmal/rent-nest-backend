package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.company.CompanySignUpRequest;
import com.rentnest.rentnest.entity.Company;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.repository.CompanyRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.ReservedSubdomains;
import com.rentnest.rentnest.service.CompanyService;
import com.rentnest.rentnest.service.PasswordService;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CompanyServiceImpl implements CompanyService {
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final PasswordService passwordService;

    @Override
    @Transactional
    public CurrentUser signUp(CompanySignUpRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (ReservedSubdomains.contains(request.subdomain())
                || companyRepository.existsBySubdomain(request.subdomain())) {
            throw new InvalidFieldException("subdomain", "This web address is taken. Try another one");
        }
        if (userRepository.existsByEmail(email)) {
            throw new InvalidFieldException("email", "This email already has an account. Log in instead");
        }
        Company company = companyRepository.save(new Company(request.companyName().trim(), request.subdomain()));
        User admin = new User(company.getId(), request.fullName().trim(), email, null, Role.COMPANY_ADMIN);
        admin.changePassword(passwordService.hash(request.password()));
        return CurrentUser.of(userRepository.save(admin), company);
    }
}
