package com.rentnest.rentnest.dto.lease;

import jakarta.validation.constraints.Size;

public record AcknowledgeRequest(
        boolean acknowledged,
        @Size(max = 1000, message = "Use at most 1,000 characters") String comment) {
}
