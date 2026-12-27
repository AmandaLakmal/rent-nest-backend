package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.dto.repair.RepairAnswerRequest;
import com.rentnest.rentnest.dto.repair.RepairAssignRequest;
import com.rentnest.rentnest.dto.repair.RepairFilter;
import com.rentnest.rentnest.dto.repair.RepairOptionsResponse;
import com.rentnest.rentnest.dto.repair.RepairRequest;
import com.rentnest.rentnest.dto.repair.RepairResponse;
import com.rentnest.rentnest.dto.repair.RepairStatusRequest;
import com.rentnest.rentnest.dto.repair.RepairSummaryResponse;
import com.rentnest.rentnest.dto.repair.RepairUpdateRequest;
import com.rentnest.rentnest.security.StaffOnly;
import com.rentnest.rentnest.service.MaintenanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Everyone sees their own repairs. MaintenanceService checks the record and each step. */
@RestController
@RequestMapping("/api/maintenance")
@RequiredArgsConstructor
public class MaintenanceController {
    private static final String STAFF_OR_TENANT =
            "hasAnyRole('COMPANY_ADMIN', 'PROPERTY_MANAGER', 'LANDLORD', 'TENANT')";
    private final MaintenanceService maintenanceService;

    @GetMapping
    public PageResponse<RepairSummaryResponse> list(@RequestParam(defaultValue = "OPEN") RepairFilter filter,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return maintenanceService.list(filter, page, size);
    }

    @PreAuthorize(STAFF_OR_TENANT)
    @GetMapping("/options")
    public RepairOptionsResponse options() {
        return maintenanceService.options();
    }

    @GetMapping("/{id}")
    public RepairResponse get(@PathVariable Long id) {
        return maintenanceService.get(id);
    }

    @PreAuthorize(STAFF_OR_TENANT)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RepairResponse report(@Valid @RequestBody RepairRequest body) {
        return maintenanceService.report(body);
    }

    @StaffOnly
    @PostMapping("/{id}/assign")
    public RepairResponse assign(@PathVariable Long id, @Valid @RequestBody RepairAssignRequest body) {
        return maintenanceService.assign(id, body);
    }

    @PostMapping("/{id}/status")
    public RepairResponse changeStatus(@PathVariable Long id, @Valid @RequestBody RepairStatusRequest body) {
        return maintenanceService.changeStatus(id, body);
    }

    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'PROPERTY_MANAGER', 'LANDLORD', 'WORKER')")
    @PutMapping("/{id}")
    public RepairResponse update(@PathVariable Long id, @Valid @RequestBody RepairUpdateRequest body) {
        return maintenanceService.update(id, body);
    }

    @PreAuthorize(STAFF_OR_TENANT)
    @PostMapping("/{id}/answer")
    public RepairResponse answer(@PathVariable Long id, @Valid @RequestBody RepairAnswerRequest body) {
        return maintenanceService.answer(id, body);
    }

    @PostMapping("/{id}/photos")
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoResponse addPhoto(@PathVariable Long id, @RequestParam MultipartFile file) {
        return maintenanceService.addPhoto(id, file);
    }
}
