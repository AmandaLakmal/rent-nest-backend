package com.rentnest.rentnest.dto.lease;

import jakarta.validation.constraints.NotNull;

public record RelistRequest(@NotNull(message = "Choose yes or no") Boolean relist) {
}
