package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.audit.AuditLogResponse;
import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit-logs")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'LANDLORD')")
public class AuditLogController {
    private final AuditService auditService;

    @GetMapping
    public PageResponse<AuditLogResponse> list(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return auditService.list(page, size);
    }
}
