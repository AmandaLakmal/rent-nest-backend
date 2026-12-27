package com.rentnest.rentnest.dto.enquiry;

import com.rentnest.rentnest.entity.enums.EnquiryStatus;
import jakarta.validation.constraints.NotNull;

public record EnquiryStatusRequest(@NotNull(message = "Choose a status") EnquiryStatus status) {
}
