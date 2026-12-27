package com.rentnest.rentnest.dto.repair;

import jakarta.validation.constraints.NotNull;

public record RepairAssignRequest(@NotNull(message = "Choose a worker") Long workerId) {
}
