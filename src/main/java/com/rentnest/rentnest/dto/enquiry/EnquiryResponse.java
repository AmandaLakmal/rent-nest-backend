package com.rentnest.rentnest.dto.enquiry;

import com.rentnest.rentnest.entity.enums.EnquiryStatus;
import java.time.Instant;

public record EnquiryResponse(Long id, String unitName, String propertyName, String name, String phone, String email,
        String message, EnquiryStatus status, Instant createdAt) {
}
