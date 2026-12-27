package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.utility.SharingLeaseResponse;
import com.rentnest.rentnest.dto.utility.UtilityBillRequest;
import com.rentnest.rentnest.dto.utility.UtilityBillResponse;
import com.rentnest.rentnest.security.StaffOnly;
import com.rentnest.rentnest.service.UtilityService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@StaffOnly
@RestController
@RequestMapping("/api/utility-bills")
@RequiredArgsConstructor
public class UtilityController {
    private final UtilityService utilityService;

    @GetMapping
    public PageResponse<UtilityBillResponse> list(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return utilityService.list(page, size);
    }

    @GetMapping("/options")
    public List<SharingLeaseResponse> options(@RequestParam Long propertyId, @RequestParam LocalDate period) {
        return utilityService.options(propertyId, period);
    }

    @PostMapping("/preview")
    public List<UtilityBillResponse.Share> preview(@Valid @RequestBody UtilityBillRequest body) {
        return utilityService.preview(body);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UtilityBillResponse create(@Valid @RequestBody UtilityBillRequest body) {
        return utilityService.create(body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        utilityService.delete(id);
    }
}
