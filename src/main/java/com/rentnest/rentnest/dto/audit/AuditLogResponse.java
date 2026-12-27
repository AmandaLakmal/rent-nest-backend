package com.rentnest.rentnest.dto.audit;

import com.rentnest.rentnest.entity.enums.AuditAction;
import java.time.Instant;

public record AuditLogResponse(Long id, Instant createdAt, String userName, AuditAction action, String entityName,
        String oldValue, String newValue) {
}
