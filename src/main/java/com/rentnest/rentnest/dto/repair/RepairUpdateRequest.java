package com.rentnest.rentnest.dto.repair;

import com.rentnest.rentnest.entity.enums.RepairCategory;
import com.rentnest.rentnest.entity.enums.RepairUrgency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import java.math.BigDecimal;

/** Empty values stay as they are. */
public record RepairUpdateRequest(RepairCategory category, RepairUrgency urgency,
        @DecimalMin(value = "0", message = "Enter 0 or more")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount such as 2500") BigDecimal cost) {
}
