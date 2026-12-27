package com.rentnest.rentnest.dto.repair;

import com.rentnest.rentnest.entity.enums.RepairStatus;
import java.util.List;
import lombok.Getter;

@Getter
public enum RepairFilter {
    NEW(RepairStatus.REPORTED),
    WORKING(RepairStatus.ASSIGNED, RepairStatus.IN_PROGRESS),
    FIXED(RepairStatus.FIXED),
    CLOSED(RepairStatus.CLOSED),
    OPEN(RepairStatus.REPORTED, RepairStatus.ASSIGNED, RepairStatus.IN_PROGRESS, RepairStatus.FIXED),
    DONE(RepairStatus.FIXED, RepairStatus.CLOSED),
    ALL(RepairStatus.values());

    private final List<RepairStatus> statuses;

    RepairFilter(RepairStatus... statuses) {
        this.statuses = List.of(statuses);
    }
}
