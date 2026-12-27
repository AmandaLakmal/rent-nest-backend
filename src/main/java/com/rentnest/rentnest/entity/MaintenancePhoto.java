package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.PhotoStage;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "maintenance_photos")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MaintenancePhoto extends CompanyEntity {
    private Long requestId;
    private Long fileId;
    @Enumerated(EnumType.STRING)
    private PhotoStage stage;

    public MaintenancePhoto(MaintenanceRequest request, Long fileId, PhotoStage stage) {
        super(request.getCompanyId());
        this.requestId = request.getId();
        this.fileId = fileId;
        this.stage = stage;
    }
}
