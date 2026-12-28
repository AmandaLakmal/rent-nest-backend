package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.owner.OwnerCompanyResponse;
import com.rentnest.rentnest.dto.owner.OwnerSummaryResponse;
import com.rentnest.rentnest.entity.Company;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.repository.CompanyRepository;
import com.rentnest.rentnest.repository.CompanyRepository.CompanyCounts;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.security.ReservedSubdomains;
import com.rentnest.rentnest.service.OwnerService;
import com.rentnest.rentnest.service.PasswordService;
import java.time.Clock;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class OwnerServiceImpl implements OwnerService {
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final UnitRepository unitRepository;
    private final PasswordService passwordService;
    private final Clock clock;

    @Override
    @Transactional
    public boolean createOwner(String email, String password) {
        if (userRepository.existsByRole(Role.SYSTEM_OWNER)) {
            return false;
        }
        String address = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(address)) {
            // One email has one account, and a person in a company must not silently become the owner.
            throw new IllegalStateException("The email of the system owner already has an account in a company");
        }
        Company system = companyRepository.findBySubdomain(ReservedSubdomains.SYSTEM)
                .orElseGet(() -> companyRepository.save(new Company("RentNest", ReservedSubdomains.SYSTEM)));
        User owner = new User(system.getId(), "System owner", address, null, Role.SYSTEM_OWNER);
        owner.changePassword(passwordService.hash(password));
        userRepository.save(owner);
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public OwnerSummaryResponse summary() {
        return new OwnerSummaryResponse(companyRepository.countReal(), companyRepository.countSwitchedOff(),
                companyRepository.countUnits(), unitRepository.countPublic());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OwnerCompanyResponse> companies(int page, int size) {
        return PageResponse.of(companyRepository.findCounts(
                PageResponse.request(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))),
                OwnerServiceImpl::toResponse);
    }

    @Override
    @Transactional
    public void changeAccess(Long companyId, boolean on) {
        Company company = companyRepository.findReal(companyId)
                .orElseThrow(() -> new NotFoundException("Company not found"));
        if (company.isOn() != on) {
            company.setSwitchedOffAt(on ? null : clock.instant());
            log.info("Company {} was switched {} by the system owner", companyId, on ? "on" : "off");
        }
    }

    private static OwnerCompanyResponse toResponse(CompanyCounts row) {
        Company c = row.getCompany();
        return new OwnerCompanyResponse(c.getId(), c.getName(), c.getSubdomain(), c.getCreatedAt(),
                c.getSwitchedOffAt(), row.getUsers(), row.getUnits(), row.getAvailable());
    }
}
