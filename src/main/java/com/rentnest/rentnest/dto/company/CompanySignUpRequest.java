package com.rentnest.rentnest.dto.company;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Without a company name and a web address, the person works alone and both are made from their name. */
public record CompanySignUpRequest(
        @Pattern(regexp = "(?s).*\\S.*", message = "Enter your company name")
        @Size(max = 120, message = "Use at most 120 characters") String companyName,
        @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,28}[a-z0-9]$",
                message = "Use 3 to 30 small letters, numbers or hyphens") String subdomain,
        @NotBlank(message = "Enter your name") @Size(max = 120, message = "Use at most 120 characters") String fullName,
        @NotBlank(message = "Enter your email") @Email(message = "Enter a valid email")
        @Size(max = 190, message = "This email is too long") String email,
        @NotBlank(message = "Enter a password") @Size(min = 8, message = "Use at least 8 characters") String password) {

    public boolean worksAlone() {
        return companyName == null && subdomain == null;
    }
}
