package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.property.PersonResponse;
import com.rentnest.rentnest.dto.property.PropertyManagersRequest;
import com.rentnest.rentnest.dto.property.PropertyPeopleResponse;
import com.rentnest.rentnest.dto.property.PropertyRequest;
import com.rentnest.rentnest.dto.property.PropertyResponse;
import com.rentnest.rentnest.dto.property.PropertySummaryResponse;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.PropertyManager;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.UnitPhoto;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.PropertyMapper;
import com.rentnest.rentnest.repository.PropertyManagerRepository;
import com.rentnest.rentnest.repository.PropertyRepository;
import com.rentnest.rentnest.repository.UnitPhotoRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import com.rentnest.rentnest.service.PropertyService;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PropertyServiceImpl implements PropertyService {
    /** An admin can own properties too, because a landlord who works alone is the admin. */
    private static final Set<Role> CAN_OWN = Set.of(Role.LANDLORD, Role.COMPANY_ADMIN);

    private final PropertyRepository propertyRepository;
    private final PropertyManagerRepository managerRepository;
    private final UnitRepository unitRepository;
    private final UnitPhotoRepository photoRepository;
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUser;
    private final PropertyMapper propertyMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PropertySummaryResponse> list(int page, int size) {
        CurrentUser user = currentUser.get();
        Page<Property> found = propertyRepository.findVisible(PropertyScope.of(user),
                PageResponse.request(page, size, Sort.by("name", "id")));
        Map<Long, Map<UnitStatus, Long>> counts = new HashMap<>();
        unitRepository.countByStatus(user.companyId(), found.map(Property::getId).getContent())
                .forEach(c -> counts.computeIfAbsent(c.getPropertyId(), k -> new EnumMap<>(UnitStatus.class))
                        .put(c.getStatus(), c.getTotal()));
        return PageResponse.of(found, p -> {
            Map<UnitStatus, Long> units = counts.getOrDefault(p.getId(), Map.of());
            return new PropertySummaryResponse(p.getId(), p.getName(), p.getAddress(), p.getArea(),
                    p.getDistrict(), units.values().stream().mapToLong(Long::longValue).sum(),
                    units.getOrDefault(UnitStatus.AVAILABLE, 0L), units.getOrDefault(UnitStatus.OCCUPIED, 0L));
        });
    }

    @Override
    @Transactional(readOnly = true)
    public PropertyResponse get(Long id) {
        return toResponse(find(id));
    }

    @Override
    @Transactional
    public PropertyResponse create(PropertyRequest request) {
        CurrentUser user = currentUser.get();
        checkLandlord(request.landlordId(), user);
        Property property = new Property(user.companyId());
        fill(property, request);
        propertyRepository.save(property);
        if (user.role() == Role.PROPERTY_MANAGER) {
            // Otherwise the manager could not see the property they just added.
            managerRepository.save(new PropertyManager(property, user.id()));
        }
        return toResponse(property);
    }

    @Override
    @Transactional
    public PropertyResponse update(Long id, PropertyRequest request) {
        CurrentUser user = currentUser.get();
        Property property = find(id);
        if (!request.landlordId().equals(property.getLandlordId())) {
            if (user.role() != Role.COMPANY_ADMIN) {
                throw new InvalidFieldException("landlordId", "Only an admin can change the landlord");
            }
            checkLandlord(request.landlordId(), user);
        }
        fill(property, request);
        return toResponse(property);
    }

    @Override
    @Transactional
    public void archive(Long id) {
        Property property = find(id);
        List<Unit> units = unitsOf(property);
        if (units.stream().anyMatch(u -> u.getStatus() == UnitStatus.OCCUPIED)) {
            throw new BusinessRuleException("Somebody still rents a unit here. End the lease first");
        }
        property.setArchived(true);
        units.forEach(u -> u.setArchived(true));
    }

    @Override
    @Transactional
    public PropertyResponse setManagers(Long id, PropertyManagersRequest request) {
        Property property = find(id);
        List<User> managers = userRepository.findByCompanyIdAndIdIn(property.getCompanyId(), request.userIds());
        if (managers.size() != request.userIds().size()
                || managers.stream().anyMatch(m -> m.getRole() != Role.PROPERTY_MANAGER || !m.isActive())) {
            throw new InvalidFieldException("userIds", "Choose active property managers only");
        }
        managerRepository.removeAll(property.getCompanyId(), id);
        managers.forEach(m -> managerRepository.save(new PropertyManager(property, m.getId())));
        return toResponse(property);
    }

    @Override
    @Transactional(readOnly = true)
    public PropertyPeopleResponse people() {
        CurrentUser user = currentUser.get();
        return new PropertyPeopleResponse(
                people(user, CAN_OWN).stream().filter(p -> user.role() != Role.LANDLORD || p.id().equals(user.id()))
                        .toList(),
                user.role() == Role.COMPANY_ADMIN ? people(user, Set.of(Role.PROPERTY_MANAGER)) : List.of());
    }

    private List<PersonResponse> people(CurrentUser user, Set<Role> roles) {
        return userRepository.findByCompanyIdAndRoleInAndActiveTrueOrderByFullName(user.companyId(), roles).stream()
                .map(propertyMapper::toPerson).toList();
    }

    private Property find(Long id) {
        return propertyRepository.findVisible(id, PropertyScope.of(currentUser.get()))
                .orElseThrow(() -> new NotFoundException("Property not found"));
    }

    private void checkLandlord(Long landlordId, CurrentUser user) {
        if (user.role() == Role.LANDLORD && !landlordId.equals(user.id())) {
            throw new InvalidFieldException("landlordId", "You can only add your own properties");
        }
        userRepository.findByIdAndCompanyId(landlordId, user.companyId())
                .filter(u -> u.isActive() && CAN_OWN.contains(u.getRole()))
                .orElseThrow(() -> new InvalidFieldException("landlordId", "Choose a landlord from the list"));
    }

    private static void fill(Property property, PropertyRequest request) {
        property.setName(request.name().trim());
        property.setAddress(request.address().trim());
        property.setArea(request.area().trim());
        property.setDistrict(request.district());
        property.setLandlordId(request.landlordId());
    }

    private List<Unit> unitsOf(Property property) {
        return unitRepository.findByCompanyIdAndPropertyIdAndArchivedFalseOrderByNameAscIdAsc(
                property.getCompanyId(), property.getId());
    }

    private PropertyResponse toResponse(Property property) {
        Long companyId = property.getCompanyId();
        List<Unit> units = unitsOf(property);
        Map<Long, List<UnitPhoto>> photos = photoRepository
                .findByUnitIdInOrderBySortOrderAscIdAsc(units.stream().map(Unit::getId).toList()).stream()
                .collect(Collectors.groupingBy(UnitPhoto::getUnitId));
        List<Long> managerIds = managerRepository.findByCompanyIdAndPropertyId(companyId, property.getId()).stream()
                .map(PropertyManager::getUserId).toList();
        PersonResponse landlord = userRepository.findByIdAndCompanyId(property.getLandlordId(), companyId)
                .map(propertyMapper::toPerson).orElseThrow();
        return new PropertyResponse(property.getId(), property.getName(), property.getAddress(), property.getArea(),
                property.getDistrict(), landlord,
                userRepository.findByCompanyIdAndIdIn(companyId, managerIds).stream().map(propertyMapper::toPerson)
                        .toList(),
                units.stream().map(u -> propertyMapper.toUnit(u, photos.getOrDefault(u.getId(), List.of())))
                        .toList());
    }
}
