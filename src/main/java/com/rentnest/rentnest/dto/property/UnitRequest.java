package com.rentnest.rentnest.dto.property;

import com.rentnest.rentnest.entity.enums.UnitFeature;
import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.entity.enums.UnitType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Set;

public record UnitRequest(
        @NotBlank(message = "Enter a name, such as Annexe A") @Size(max = 80, message = "Use at most 80 characters") String name,
        @NotNull(message = "Choose the type") UnitType type,
        @NotNull(message = "Enter the number of bedrooms") @Min(value = 0, message = "Enter 0 or more")
        @Max(value = 50, message = "Enter at most 50") Integer bedrooms,
        @NotNull(message = "Enter the number of bathrooms") @Min(value = 0, message = "Enter 0 or more")
        @Max(value = 50, message = "Enter at most 50") Integer bathrooms,
        @Min(value = 1, message = "Enter the size in square feet")
        @Max(value = 1_000_000, message = "Enter the size in square feet") Integer floorArea,
        Set<UnitFeature> features,
        @NotNull(message = "Enter the monthly rent") @DecimalMin(value = "0.01", message = "Rent must be more than 0")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount such as 45000 or 45000.50") BigDecimal monthlyRent,
        @NotNull(message = "Choose if the unit is listed") UnitStatus status,
        @Size(max = 120, message = "Use at most 120 characters") String listingTitle,
        @Size(max = 2000, message = "Use at most 2,000 characters") String description) {
}
