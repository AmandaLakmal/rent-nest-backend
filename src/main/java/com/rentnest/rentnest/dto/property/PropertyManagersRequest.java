package com.rentnest.rentnest.dto.property;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record PropertyManagersRequest(
        @NotNull(message = "Choose the managers") @Size(max = 50, message = "Choose at most 50 managers") Set<@NotNull Long> userIds) {
}
