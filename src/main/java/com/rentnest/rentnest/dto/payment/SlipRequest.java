package com.rentnest.rentnest.dto.payment;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.web.multipart.MultipartFile;

public record SlipRequest(
        @NotNull(message = "Enter the amount") @DecimalMin(value = "0.01", message = "Enter an amount more than 0")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount such as 45000") BigDecimal amount,
        @NotNull(message = "Choose the day you paid") LocalDate paidOn,
        @NotNull(message = "Choose a photo or PDF of the slip") MultipartFile file) {
}
