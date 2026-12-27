package com.rentnest.rentnest.dto.enquiry;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EnquiryRequest(
        @NotBlank(message = "Enter your name") @Size(max = 120, message = "Use at most 120 characters") String name,
        @Pattern(regexp = "^$|^\\+?[0-9 ]{9,18}$", message = "Enter a phone number such as 077 123 4567") String phone,
        @Email(message = "Enter a valid email") @Size(max = 190, message = "This email is too long") String email,
        @NotBlank(message = "Write a short message") @Size(max = 1000, message = "Use at most 1,000 characters") String message) {
}
