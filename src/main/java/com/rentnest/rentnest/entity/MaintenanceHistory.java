package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.RepairStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "maintenance_history")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MaintenanceHistory extends CompanyEntity {
    private Long requestId;
    /** Empty for the report itself. */
    @Enumerated(EnumType.STRING)
    private RepairStatus oldStatus;
    @Enumerated(EnumType.STRING)
    private RepairStatus newStatus;
    private Long changedBy;
    /** The worker's name for an assignment, or the reason for reopening or closing. */
    private String note;

    public MaintenanceHistory(MaintenanceRequest request, RepairStatus oldStatus, Long changedBy, String note) {
        super(request.getCompanyId());
        this.requestId = request.getId();
        this.oldStatus = oldStatus;
        this.newStatus = request.getStatus();
        this.changedBy = changedBy;
        this.note = note;
    }
}
