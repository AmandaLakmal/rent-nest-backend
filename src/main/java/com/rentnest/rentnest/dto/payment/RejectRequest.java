package com.rentnest.rentnest.dto.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectRequest(
        @NotBlank(message = "Write the reason") @Size(max = 300, message = "Use at most 300 characters") String reason) {
}
