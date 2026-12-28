package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.enquiry.EnquiryRequest;
import com.rentnest.rentnest.dto.listing.ListingAreaResponse;
import com.rentnest.rentnest.dto.listing.ListingResponse;
import com.rentnest.rentnest.entity.enums.District;
import com.rentnest.rentnest.entity.enums.UnitType;
import com.rentnest.rentnest.service.EnquiryService;
import com.rentnest.rentnest.service.FileService;
import com.rentnest.rentnest.service.FileService.FileContent;
import com.rentnest.rentnest.service.ListingService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/listings")
@RequiredArgsConstructor
public class ListingController {
    private final ListingService listingService;
    private final EnquiryService enquiryService;
    private final FileService fileService;

    @GetMapping
    public PageResponse<ListingResponse> search(@RequestParam(required = false) District district,
            @RequestParam(required = false) String area,
            @RequestParam(required = false) UnitType type, @RequestParam(required = false) BigDecimal maxRent,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return listingService.search(district, area, type, maxRent, page, size);
    }

    @GetMapping("/areas")
    public List<ListingAreaResponse> areas() {
        return listingService.areas();
    }

    @GetMapping("/{id}")
    public ListingResponse get(@PathVariable Long id) {
        return listingService.get(id);
    }

    @GetMapping("/{id}/photos/{photoId}")
    public ResponseEntity<Resource> photo(@PathVariable Long id, @PathVariable Long photoId) {
        FileContent photo = fileService.openPublicPhoto(id, photoId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(photo.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePublic()).body(photo.resource());
    }

    @PostMapping("/{id}/enquiries")
    @ResponseStatus(HttpStatus.CREATED)
    public void enquire(@PathVariable Long id, @Valid @RequestBody EnquiryRequest body) {
        enquiryService.send(id, body);
    }
}
