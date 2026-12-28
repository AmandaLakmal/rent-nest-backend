package com.rentnest.rentnest.dto.owner;

import jakarta.validation.constraints.NotNull;

public record CompanyAccessRequest(@NotNull(message = "Choose on or off") Boolean on) {
}
