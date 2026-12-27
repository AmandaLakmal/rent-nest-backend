package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.enquiry.EnquiryRequest;
import com.rentnest.rentnest.dto.enquiry.EnquiryResponse;
import com.rentnest.rentnest.entity.Enquiry;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.enums.EnquiryStatus;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.repository.EnquiryRepository;
import com.rentnest.rentnest.repository.EnquiryRepository.EnquiryRow;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UnitRepository.PublicUnit;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import com.rentnest.rentnest.service.EnquiryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EnquiryServiceImpl implements EnquiryService {
    private final EnquiryRepository enquiryRepository;
    private final UnitRepository unitRepository;
    private final CurrentUserProvider currentUser;

    @Override
    @Transactional
    public void send(Long unitId, EnquiryRequest request) {
        String phone = emptyToNull(request.phone());
        String email = emptyToNull(request.email());
        if (phone == null && email == null) {
            throw new InvalidFieldException("phone", "Enter a phone number or an email, so they can answer you");
        }
        Unit unit = unitRepository.findPublic(unitId).map(PublicUnit::getUnit)
                .orElseThrow(() -> new NotFoundException("This place is no longer available"));
        enquiryRepository.save(new Enquiry(unit, request.name().trim(), phone, email, request.message().trim()));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EnquiryResponse> list(EnquiryStatus status, int page, int size) {
        return PageResponse.of(
                enquiryRepository.findVisible(status, PropertyScope.of(currentUser.get()),
                        PageResponse.request(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))),
                EnquiryServiceImpl::toResponse);
    }

    @Override
    @Transactional
    public EnquiryResponse changeStatus(Long id, EnquiryStatus status) {
        EnquiryRow row = enquiryRepository.findVisible(id, PropertyScope.of(currentUser.get()))
                .orElseThrow(() -> new NotFoundException("Enquiry not found"));
        row.getEnquiry().setStatus(status);
        return toResponse(row);
    }

    private static EnquiryResponse toResponse(EnquiryRow row) {
        Enquiry e = row.getEnquiry();
        return new EnquiryResponse(e.getId(), row.getUnitName(), row.getPropertyName(), e.getName(), e.getPhone(),
                e.getEmail(), e.getMessage(), e.getStatus(), e.getCreatedAt());
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
