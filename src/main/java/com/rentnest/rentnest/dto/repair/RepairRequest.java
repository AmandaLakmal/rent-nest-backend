package com.rentnest.rentnest.dto.repair;

import com.rentnest.rentnest.entity.enums.RepairCategory;
import com.rentnest.rentnest.entity.enums.RepairUrgency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Category and urgency can be empty. Staff set them later. */
public record RepairRequest(
        @NotNull(message = "Choose the unit") Long unitId,
        @NotBlank(message = "Write what is wrong") @Size(max = 120, message = "Use at most 120 characters") String title,
        @Size(max = 2000, message = "Use at most 2,000 characters") String description,
        RepairCategory category, RepairUrgency urgency) {
}
