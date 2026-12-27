package com.rentnest.rentnest.dto.utility;

import com.rentnest.rentnest.entity.enums.SplitMethod;
import com.rentnest.rentnest.entity.enums.UtilityType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** @param period any day of the month the bill is for */
public record UtilityBillRequest(
        @NotNull(message = "Choose the property") Long propertyId,
        @NotNull(message = "Choose electricity or water") UtilityType type,
        @NotNull(message = "Choose the month") LocalDate period,
        @NotNull(message = "Enter the amount") @DecimalMin(value = "0.01", message = "Enter an amount more than 0")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount such as 12000") BigDecimal amount,
        @NotNull(message = "Choose how to split it") SplitMethod splitMethod,
        @NotEmpty(message = "Choose who shares this bill") @Size(max = 100, message = "Choose at most 100")
        List<@NotNull @Valid Share> shares) {
    public record Share(@NotNull Long leaseId,
            @DecimalMin(value = "0.01", message = "Enter more than 0")
            @Digits(integer = 3, fraction = 2, message = "Enter a number such as 33.33") BigDecimal percentage) {
    }
}
