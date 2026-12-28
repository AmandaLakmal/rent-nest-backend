package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.listing.ListingAreaResponse;
import com.rentnest.rentnest.dto.listing.ListingResponse;
import com.rentnest.rentnest.dto.listing.ListingSearch;
import com.rentnest.rentnest.entity.UnitPhoto;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.PropertyMapper;
import com.rentnest.rentnest.repository.UnitPhotoRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UnitRepository.PublicUnit;
import com.rentnest.rentnest.service.ListingService;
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
    public PageResponse<ListingResponse> search(ListingSearch search, int page, int size) {
        Page<PublicUnit> found = unitRepository.findPublic(search,
                PageResponse.request(page, size, order(search)));
        Map<Long, List<UnitPhoto>> photos = photoRepository.findByUnitIdInOrderBySortOrderAscIdAsc(
                        found.map(f -> f.getUnit().getId()).getContent()).stream()
                .collect(Collectors.groupingBy(UnitPhoto::getUnitId));
        return PageResponse.of(found,
                f -> propertyMapper.toListing(f, photos.getOrDefault(f.getUnit().getId(), List.of())));
    }

    /** Newest first when two homes are equal, so no home is repeated or missed on the next page. */
    private static Sort order(ListingSearch search) {
        Sort newest = Sort.by(Sort.Direction.DESC, "createdAt", "id");
        return switch (search.sort()) {
            case NEWEST -> newest;
            case RENT_LOW -> Sort.by("monthlyRent").and(newest);
            case RENT_HIGH -> Sort.by(Sort.Direction.DESC, "monthlyRent").and(newest);
            case LARGEST -> Sort.by(Sort.Direction.DESC, "floorArea").and(newest);
        };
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
