package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.property.PropertyManagersRequest;
import com.rentnest.rentnest.dto.property.PropertyPeopleResponse;
import com.rentnest.rentnest.dto.property.PropertyRequest;
import com.rentnest.rentnest.dto.property.PropertyResponse;
import com.rentnest.rentnest.dto.property.PropertySummaryResponse;
import com.rentnest.rentnest.dto.property.UnitRequest;
import com.rentnest.rentnest.dto.property.UnitResponse;
import com.rentnest.rentnest.security.StaffOnly;
import com.rentnest.rentnest.service.PropertyService;
import com.rentnest.rentnest.service.UnitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@StaffOnly
@RestController
@RequestMapping("/api/properties")
@RequiredArgsConstructor
public class PropertyController {
    private final PropertyService propertyService;
    private final UnitService unitService;

    @GetMapping
    public PageResponse<PropertySummaryResponse> list(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return propertyService.list(page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PropertyResponse create(@Valid @RequestBody PropertyRequest body) {
        return propertyService.create(body);
    }

    @GetMapping("/people")
    public PropertyPeopleResponse people() {
        return propertyService.people();
    }

    @GetMapping("/{id}")
    public PropertyResponse get(@PathVariable Long id) {
        return propertyService.get(id);
    }

    @PutMapping("/{id}")
    public PropertyResponse update(@PathVariable Long id, @Valid @RequestBody PropertyRequest body) {
        return propertyService.update(id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable Long id) {
        propertyService.archive(id);
    }

    @PutMapping("/{id}/managers")
    @PreAuthorize("hasRole('COMPANY_ADMIN')")
    public PropertyResponse setManagers(@PathVariable Long id, @Valid @RequestBody PropertyManagersRequest body) {
        return propertyService.setManagers(id, body);
    }

    @PostMapping("/{id}/units")
    @ResponseStatus(HttpStatus.CREATED)
    public UnitResponse addUnit(@PathVariable Long id, @Valid @RequestBody UnitRequest body) {
        return unitService.create(id, body);
    }
}
