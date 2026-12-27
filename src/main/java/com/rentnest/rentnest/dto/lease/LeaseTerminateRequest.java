package com.rentnest.rentnest.dto.lease;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** @param lastDay not needed when the lease has not started, because it is then cancelled at once */
public record LeaseTerminateRequest(
        LocalDate lastDay,
        @NotBlank(message = "Write the reason") @Size(max = 300, message = "Use at most 300 characters") String reason) {
}
