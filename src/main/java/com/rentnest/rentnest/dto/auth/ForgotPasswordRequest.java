package com.rentnest.rentnest.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
        @NotBlank(message = "Enter your email") @Email(message = "Enter a valid email")
        @Size(max = 190, message = "This email is too long") String email) {
}
