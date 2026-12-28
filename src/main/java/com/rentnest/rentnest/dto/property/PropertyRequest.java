package com.rentnest.rentnest.dto.property;

import com.rentnest.rentnest.entity.enums.District;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PropertyRequest(
        @NotBlank(message = "Enter a name for the property") @Size(max = 120, message = "Use at most 120 characters") String name,
        @NotBlank(message = "Enter the address") @Size(max = 255, message = "Use at most 255 characters") String address,
        @NotBlank(message = "Enter the area, such as Nugegoda") @Size(max = 60, message = "Use at most 60 characters") String area,
        @NotNull(message = "Choose the district") District district,
        @NotNull(message = "Choose the landlord") Long landlordId) {
}
