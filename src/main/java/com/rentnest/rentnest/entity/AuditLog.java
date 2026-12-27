package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.AuditAction;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** Can be added and read, never changed. */
@Getter
@Entity
@Immutable
@Table(name = "audit_logs")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLog extends CompanyEntity {
    private Long userId;
    private Long propertyId;

    @Enumerated(EnumType.STRING)
    private AuditAction action;

    private String entityType;
    private Long entityId;
    private String entityName;
    private String oldValue;
    private String newValue;

    public AuditLog(Long companyId, Long userId, Long propertyId, AuditAction action, String entityType,
            Long entityId, String entityName, String oldValue, String newValue) {
        super(companyId);
        this.userId = userId;
        this.propertyId = propertyId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.entityName = entityName;
        this.oldValue = oldValue;
        this.newValue = newValue;
    }
}
