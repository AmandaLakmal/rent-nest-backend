package com.rentnest.rentnest.dto.lease;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record LeaseRequest(
        @NotNull(message = "Choose the unit") Long unitId,
        @NotNull(message = "Choose the tenant") Long tenantId,
        @NotNull(message = "Choose the first day") LocalDate startDate,
        @NotNull(message = "Choose the last day") LocalDate endDate,
        @NotNull(message = "Enter the monthly rent") @DecimalMin(value = "0.01", message = "Rent must be more than 0")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount such as 45000 or 45000.50") BigDecimal rent,
        @NotNull(message = "Enter the deposit, or 0") @DecimalMin(value = "0", message = "Enter 0 or more")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount such as 90000") BigDecimal deposit,
        @NotNull(message = "Choose the day rent is due") @Min(value = 1, message = "Choose a day from 1 to 28")
        @Max(value = 28, message = "Choose a day from 1 to 28") Integer dueDay,
        @NotNull(message = "Enter the late fee, or 0") @DecimalMin(value = "0", message = "Enter 0 or more")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount such as 1000") BigDecimal lateFee,
        @NotNull(message = "Enter the extra days, or 0") @Min(value = 0, message = "Enter a number from 0 to 30")
        @Max(value = 30, message = "Enter a number from 0 to 30") Integer lateGraceDays,
        @NotNull(message = "Enter how many people live there") @Min(value = 1, message = "Enter a number from 1 to 100")
        @Max(value = 100, message = "Enter a number from 1 to 100") Integer occupants,
        @NotNull(message = "Send the clauses") @Size(max = 50, message = "Use at most 50 clauses")
        List<@NotBlank(message = "Write the clause or remove it")
        @Size(max = 2000, message = "Use at most 2,000 characters in a clause") String> clauses) {
}
