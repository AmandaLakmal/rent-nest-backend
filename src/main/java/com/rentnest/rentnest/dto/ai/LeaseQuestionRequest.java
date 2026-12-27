package com.rentnest.rentnest.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LeaseQuestionRequest(
        @NotNull(message = "Choose the lease") Long leaseId,
        @NotBlank(message = "Write your question") @Size(max = 500, message = "Use at most 500 characters") String question) {
}
