package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.property.UnitRequest;
import com.rentnest.rentnest.dto.property.UnitResponse;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.PropertyMapper;
import com.rentnest.rentnest.repository.PropertyRepository;
import com.rentnest.rentnest.repository.UnitPhotoRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import com.rentnest.rentnest.service.AuditService;
import com.rentnest.rentnest.service.UnitService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UnitServiceImpl implements UnitService {
    private final UnitRepository unitRepository;
    private final UnitPhotoRepository photoRepository;
    private final PropertyRepository propertyRepository;
    private final AuditService auditService;
    private final CurrentUserProvider currentUser;
    private final PropertyMapper propertyMapper;

    @Override
    @Transactional(readOnly = true)
    public UnitResponse get(Long id) {
        return toResponse(unitRepository.findVisible(id, scope()).orElseThrow(UnitServiceImpl::notFound));
    }

    @Override
    @Transactional
    public UnitResponse create(Long propertyId, UnitRequest request) {
        Unit unit = new Unit(findProperty(propertyId));
        if (request.status() == UnitStatus.OCCUPIED) {
            throw onlyByLease();
        }
        fill(unit, request);
        return toResponse(unitRepository.save(unit));
    }

    @Override
    @Transactional
    public UnitResponse update(Long id, UnitRequest request) {
        Unit unit = findForChange(id);
        if (request.status() != unit.getStatus()
                && (request.status() == UnitStatus.OCCUPIED || unit.getStatus() == UnitStatus.OCCUPIED)) {
            throw onlyByLease();
        }
        BigDecimal oldRent = unit.getMonthlyRent();
        fill(unit, request);
        if (oldRent.compareTo(unit.getMonthlyRent()) != 0) {
            auditService.rentChanged(unit, findProperty(unit.getPropertyId()).getName(), oldRent,
                    unit.getMonthlyRent());
        }
        return toResponse(unit);
    }

    @Override
    @Transactional
    public void archive(Long id) {
        Unit unit = findForChange(id);
        if (unit.getStatus() == UnitStatus.OCCUPIED) {
            throw new BusinessRuleException("Somebody still rents this unit. End the lease first");
        }
        unit.setArchived(true);
    }

    /** Locks first and checks permission second, so the permission check sees the newest data. */
    private Unit findForChange(Long id) {
        Unit unit = unitRepository.findForChange(id, currentUser.get().companyId())
                .orElseThrow(UnitServiceImpl::notFound);
        if (propertyRepository.findVisible(unit.getPropertyId(), scope()).isEmpty()) {
            throw notFound();
        }
        return unit;
    }

    private Property findProperty(Long id) {
        return propertyRepository.findVisible(id, scope())
                .orElseThrow(() -> new NotFoundException("Property not found"));
    }

    private PropertyScope scope() {
        return PropertyScope.of(currentUser.get());
    }

    private static void fill(Unit unit, UnitRequest request) {
        unit.setName(request.name().trim());
        unit.setType(request.type());
        unit.setBedrooms(request.bedrooms());
        unit.setBathrooms(request.bathrooms());
        unit.setFloorArea(request.floorArea());
        unit.setFeatures(request.features() == null ? Set.of() : request.features());
        unit.setMonthlyRent(request.monthlyRent().setScale(2));
        unit.setStatus(request.status());
        unit.setListingTitle(emptyToNull(request.listingTitle()));
        unit.setDescription(emptyToNull(request.description()));
    }

    private UnitResponse toResponse(Unit unit) {
        return propertyMapper.toUnit(unit,
                photoRepository.findByUnitIdInOrderBySortOrderAscIdAsc(List.of(unit.getId())));
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Unit not found");
    }

    private static InvalidFieldException onlyByLease() {
        return new InvalidFieldException("status", "Only a lease can make a unit occupied or free");
    }
}
