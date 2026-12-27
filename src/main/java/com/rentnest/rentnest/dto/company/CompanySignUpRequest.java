package com.rentnest.rentnest.dto.company;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CompanySignUpRequest(
        @NotBlank(message = "Enter your company name") @Size(max = 120, message = "Use at most 120 characters") String companyName,
        @NotBlank(message = "Choose a web address")
        @Pattern(regexp = "^$|^[a-z0-9][a-z0-9-]{1,28}[a-z0-9]$",
                message = "Use 3 to 30 small letters, numbers or hyphens") String subdomain,
        @NotBlank(message = "Enter your name") @Size(max = 120, message = "Use at most 120 characters") String fullName,
        @NotBlank(message = "Enter your email") @Email(message = "Enter a valid email")
        @Size(max = 190, message = "This email is too long") String email,
        @NotBlank(message = "Enter a password") @Size(min = 8, message = "Use at least 8 characters") String password) {
}
