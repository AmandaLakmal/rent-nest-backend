package com.rentnest.rentnest.dto.lease;

import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.entity.enums.InspectionType;
import java.time.Instant;
import java.util.List;

/** @param leaseId differs from the lease asked for when a renewal uses the move-in record of the first lease */
public record InspectionResponse(Long id, Long leaseId, InspectionType type, Instant createdAt,
        Instant acknowledgedAt, String tenantComment, List<Room> items) {
    public record Room(Long id, String room, String note, List<PhotoResponse> photos) {
    }
}
