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
import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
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
        String fullName = request.fullName().trim();
        if (!request.worksAlone()) {
            checkCompany(request);
        }
        if (userRepository.existsByEmail(email)) {
            throw new InvalidFieldException("email", "This email already has an account. Log in instead");
        }
        Company company = companyRepository.save(request.worksAlone()
                ? new Company(fullName, freeAddress(fullName))
                : new Company(request.companyName().trim(), request.subdomain()));
        User admin = new User(company.getId(), fullName, email, null, Role.COMPANY_ADMIN);
        admin.changePassword(passwordService.hash(request.password()));
        return CurrentUser.of(userRepository.save(admin), company);
    }

    private void checkCompany(CompanySignUpRequest request) {
        if (request.companyName() == null) {
            throw new InvalidFieldException("companyName", "Enter your company name");
        }
        if (request.subdomain() == null) {
            throw new InvalidFieldException("subdomain", "Choose a web address");
        }
        if (ReservedSubdomains.contains(request.subdomain())
                || companyRepository.existsBySubdomain(request.subdomain())) {
            throw new InvalidFieldException("subdomain", "This web address is taken. Try another one");
        }
    }

    /** Nimal Perera gets nimal-perera, and the next one gets nimal-perera-2. */
    private String freeAddress(String name) {
        String plain = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        String start = trimHyphens(plain.replaceAll("[^a-z0-9]+", "-"));
        // An address has at most 30 characters, so this leaves room for the number.
        start = trimHyphens(start.substring(0, Math.min(start.length(), 24)));
        if (start.length() < 3) {
            start = "landlord";
        }
        Set<String> used = companyRepository.findSubdomainsStartingWith(start);
        String address = start;
        for (int i = 2; used.contains(address) || ReservedSubdomains.contains(address); i++) {
            address = start + "-" + i;
        }
        return address;
    }

    private static String trimHyphens(String text) {
        return text.replaceAll("^-+|-+$", "");
    }
}
