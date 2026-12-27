package com.rentnest.rentnest.dto.repair;

import com.rentnest.rentnest.dto.property.PersonResponse;
import com.rentnest.rentnest.entity.enums.PhotoStage;
import com.rentnest.rentnest.entity.enums.RepairCategory;
import com.rentnest.rentnest.entity.enums.RepairStatus;
import com.rentnest.rentnest.entity.enums.RepairUrgency;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * @param reporterPhone for staff and the worker, who may need to arrange a visit
 * @param cost empty for tenants
 */
public record RepairResponse(Long id, String title, String description, RepairCategory category, RepairUrgency urgency,
        RepairStatus status, String unitName, String propertyName, String address, String reporterName,
        String reporterPhone, PersonResponse worker, BigDecimal cost, Instant createdAt, List<Photo> photos,
        List<Step> history) {
    public record Photo(Long id, String url, PhotoStage stage) {
    }

    public record Step(RepairStatus from, RepairStatus to, String by, Instant at, String note) {
    }
}
