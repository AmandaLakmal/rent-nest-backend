package com.rentnest.rentnest.dto.lease;

import com.rentnest.rentnest.entity.enums.InspectionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** @param type needed for a new record, ignored when changing one */
public record InspectionRequest(
        InspectionType type,
        @NotEmpty(message = "Add at least one room") @Size(max = 40, message = "Use at most 40 rooms")
        List<@NotNull @Valid Room> items) {
    /** @param id empty for a new room */
    public record Room(
            Long id,
            @NotBlank(message = "Enter the room") @Size(max = 80, message = "Use at most 80 characters") String room,
            @NotBlank(message = "Describe the condition")
            @Size(max = 1000, message = "Use at most 1,000 characters") String note) {
    }
}
