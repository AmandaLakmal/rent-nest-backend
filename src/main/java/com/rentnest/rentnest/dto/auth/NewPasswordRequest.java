package com.rentnest.rentnest.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Used to accept an invite and to reset a password. */
public record NewPasswordRequest(
        @NotBlank(message = "This link is not complete") @Size(max = 200, message = "This link is not valid") String token,
        @NotBlank(message = "Enter a password") @Size(min = 8, message = "Use at least 8 characters") String password) {
}
