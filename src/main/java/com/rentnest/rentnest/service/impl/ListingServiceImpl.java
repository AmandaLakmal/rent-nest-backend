package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.listing.ListingAreaResponse;
import com.rentnest.rentnest.dto.listing.ListingResponse;
import com.rentnest.rentnest.entity.UnitPhoto;
import com.rentnest.rentnest.entity.enums.District;
import com.rentnest.rentnest.entity.enums.UnitType;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.PropertyMapper;
import com.rentnest.rentnest.repository.UnitPhotoRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UnitRepository.PublicUnit;
import com.rentnest.rentnest.service.ListingService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ListingServiceImpl implements ListingService {
    private final UnitRepository unitRepository;
    private final UnitPhotoRepository photoRepository;
    private final PropertyMapper propertyMapper;

    @Override
    public PageResponse<ListingResponse> search(District district, String area, UnitType type, BigDecimal maxRent,
            int page, int size) {
        String chosenArea = area == null || area.isBlank() ? null : area.trim();
        Page<PublicUnit> found = unitRepository.findPublic(district, chosenArea, type, maxRent,
                PageResponse.request(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        Map<Long, List<UnitPhoto>> photos = photoRepository.findByUnitIdInOrderBySortOrderAscIdAsc(
                        found.map(f -> f.getUnit().getId()).getContent()).stream()
                .collect(Collectors.groupingBy(UnitPhoto::getUnitId));
        return PageResponse.of(found,
                f -> propertyMapper.toListing(f, photos.getOrDefault(f.getUnit().getId(), List.of())));
    }

    @Override
    public ListingResponse get(Long id) {
        return unitRepository.findPublic(id)
                .map(f -> propertyMapper.toListing(f,
                        photoRepository.findByUnitIdInOrderBySortOrderAscIdAsc(List.of(id))))
                .orElseThrow(() -> new NotFoundException("This place is no longer available"));
    }

    @Override
    public List<ListingAreaResponse> areas() {
        return unitRepository.findPublicAreas();
    }
}
