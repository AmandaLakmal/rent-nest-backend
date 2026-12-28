package com.rentnest.rentnest.mapper;

import com.rentnest.rentnest.dto.listing.ListingResponse;
import com.rentnest.rentnest.dto.property.PersonResponse;
import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.dto.property.UnitResponse;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.UnitPhoto;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.repository.UnitRepository.PublicUnit;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PropertyMapper {
    public PersonResponse toPerson(User user) {
        return new PersonResponse(user.getId(), user.getFullName());
    }

    public UnitResponse toUnit(Unit unit, List<UnitPhoto> photos) {
        return new UnitResponse(unit.getId(), unit.getPropertyId(), unit.getName(), unit.getType(),
                unit.getBedrooms(), unit.getBathrooms(), unit.getFloorArea(), unit.getFeatures(), unit.getMonthlyRent(),
                unit.getStatus(), unit.getListingTitle(), unit.getDescription(), photos.stream().map(this::toPhoto).toList());
    }

    public PhotoResponse toPhoto(UnitPhoto photo) {
        return new PhotoResponse(photo.getId(), "/api/files/" + photo.getFileId());
    }

    public ListingResponse toListing(PublicUnit found, List<UnitPhoto> photos) {
        Unit unit = found.getUnit();
        String title = unit.getListingTitle() != null ? unit.getListingTitle()
                : typeName(unit) + " in " + found.getArea();
        return new ListingResponse(unit.getId(), title, unit.getType(), found.getArea(),
                found.getDistrict(), unit.getBedrooms(), unit.getBathrooms(), unit.getFloorArea(),
                unit.getFeatures(), unit.getMonthlyRent(), unit.getDescription(),
                found.getCompanyName(), photos.stream()
                        .map(p -> "/api/public/listings/" + unit.getId() + "/photos/" + p.getId()).toList());
    }

    private static String typeName(Unit unit) {
        return switch (unit.getType()) {
            case HOUSE -> "House";
            case ANNEXE -> "Annexe";
            case APARTMENT -> "Apartment";
            case ROOM -> "Boarding room";
            case SHOP -> "Shop";
        };
    }
}
