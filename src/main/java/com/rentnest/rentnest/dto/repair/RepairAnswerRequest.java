package com.rentnest.rentnest.dto.repair;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RepairAnswerRequest(
        @NotBlank(message = "Write your answer") @Size(max = 500, message = "Use at most 500 characters") String answer) {
}
