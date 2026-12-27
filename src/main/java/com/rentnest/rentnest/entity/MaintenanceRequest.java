package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.RepairCategory;
import com.rentnest.rentnest.entity.enums.RepairStatus;
import com.rentnest.rentnest.entity.enums.RepairUrgency;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "maintenance_requests")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MaintenanceRequest extends CompanyEntity {
    @Setter(AccessLevel.NONE)
    private Long unitId;
    @Setter(AccessLevel.NONE)
    private Long reportedBy;
    private Long workerId;
    @Setter(AccessLevel.NONE)
    private String title;
    @Setter(AccessLevel.NONE)
    private String description;
    @Enumerated(EnumType.STRING)
    private RepairCategory category;
    @Enumerated(EnumType.STRING)
    private RepairUrgency urgency;
    @Enumerated(EnumType.STRING)
    private RepairStatus status = RepairStatus.REPORTED;
    private BigDecimal cost;

    public MaintenanceRequest(Unit unit, Long reportedBy, String title, String description) {
        super(unit.getCompanyId());
        this.unitId = unit.getId();
        this.reportedBy = reportedBy;
        this.title = title;
        this.description = description;
    }
}
