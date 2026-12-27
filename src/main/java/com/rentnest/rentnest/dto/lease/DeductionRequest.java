package com.rentnest.rentnest.dto.lease;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import org.springframework.web.multipart.MultipartFile;

public record DeductionRequest(
        @NotNull(message = "Enter the amount") @DecimalMin(value = "0.01", message = "Enter an amount more than 0")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount such as 7500") BigDecimal amount,
        @NotBlank(message = "Write the reason") @Size(max = 200, message = "Use at most 200 characters") String reason,
        MultipartFile file) {
}
