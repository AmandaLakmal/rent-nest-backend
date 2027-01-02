package com.rentnest.rentnest.dto.lease;

import com.rentnest.rentnest.entity.enums.DepositMethod;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record DepositReceivedRequest(
        @NotNull(message = "Choose the day you received it") LocalDate receivedOn,
        @NotNull(message = "Choose how it was paid") DepositMethod method) {
}
