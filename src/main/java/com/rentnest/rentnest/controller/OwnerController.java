package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.owner.CompanyAccessRequest;
import com.rentnest.rentnest.dto.owner.OwnerCompanyResponse;
import com.rentnest.rentnest.dto.owner.OwnerSummaryResponse;
import com.rentnest.rentnest.service.OwnerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** For the person who runs RentNest, not for any company. */
@RestController
@RequestMapping("/api/owner")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_OWNER')")
public class OwnerController {
    private final OwnerService ownerService;

    @GetMapping("/summary")
    public OwnerSummaryResponse summary() {
        return ownerService.summary();
    }

    @GetMapping("/companies")
    public PageResponse<OwnerCompanyResponse> companies(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ownerService.companies(page, size);
    }

    @PutMapping("/companies/{id}/access")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeAccess(@PathVariable Long id, @Valid @RequestBody CompanyAccessRequest body) {
        ownerService.changeAccess(id, body.on());
    }
}
