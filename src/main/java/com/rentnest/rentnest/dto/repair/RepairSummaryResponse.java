package com.rentnest.rentnest.dto.repair;

import com.rentnest.rentnest.entity.enums.RepairCategory;
import com.rentnest.rentnest.entity.enums.RepairStatus;
import com.rentnest.rentnest.entity.enums.RepairUrgency;
import java.time.Instant;

public record RepairSummaryResponse(Long id, String title, RepairCategory category, RepairUrgency urgency,
        RepairStatus status, String unitName, String propertyName, String workerName, Instant createdAt) {
}
