package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.RepairCategory;
import com.rentnest.rentnest.entity.enums.RepairUrgency;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** What the repair helper wrote. It changes nothing until staff use it. */
@Getter
@Setter
@Entity
@Table(name = "repair_suggestions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RepairSuggestion extends CompanyEntity {
    @Setter(AccessLevel.NONE)
    private Long requestId;
    @Enumerated(EnumType.STRING)
    private RepairCategory category;
    @Enumerated(EnumType.STRING)
    private RepairUrgency urgency;
    private String summary;
    /** Empty when the report is clear. */
    private String question;
    private String answer;

    public RepairSuggestion(MaintenanceRequest request) {
        super(request.getCompanyId());
        this.requestId = request.getId();
    }
}
