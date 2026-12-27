package com.rentnest.rentnest.dto.repair;

import com.rentnest.rentnest.entity.enums.RepairStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * @param note the reason, needed for reopening and for closing a job that was not fixed
 * @param cost optional, so a worker can finish a job in one step
 */
public record RepairStatusRequest(
        @NotNull(message = "Choose the status") RepairStatus status,
        @Size(max = 300, message = "Use at most 300 characters") String note,
        @DecimalMin(value = "0", message = "Enter 0 or more")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount such as 2500") BigDecimal cost) {
}
