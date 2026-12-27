package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.enquiry.EnquiryResponse;
import com.rentnest.rentnest.dto.enquiry.EnquiryStatusRequest;
import com.rentnest.rentnest.entity.enums.EnquiryStatus;
import com.rentnest.rentnest.security.StaffOnly;
import com.rentnest.rentnest.service.EnquiryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@StaffOnly
@RestController
@RequestMapping("/api/enquiries")
@RequiredArgsConstructor
public class EnquiryController {
    private final EnquiryService enquiryService;

    @GetMapping
    public PageResponse<EnquiryResponse> list(@RequestParam(required = false) EnquiryStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return enquiryService.list(status, page, size);
    }

    @PutMapping("/{id}")
    public EnquiryResponse changeStatus(@PathVariable Long id, @Valid @RequestBody EnquiryStatusRequest body) {
        return enquiryService.changeStatus(id, body.status());
    }
}
