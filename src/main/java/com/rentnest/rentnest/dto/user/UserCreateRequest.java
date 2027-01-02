package com.rentnest.rentnest.dto.user;

import com.rentnest.rentnest.entity.enums.InviteMethod;
import com.rentnest.rentnest.entity.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserCreateRequest(
        @NotBlank(message = "Enter the name") @Size(max = 120, message = "Use at most 120 characters") String fullName,
        @NotBlank(message = "Enter the email") @Email(message = "Enter a valid email")
        @Size(max = 190, message = "This email is too long") String email,
        @Pattern(regexp = "^$|^\\+?[0-9 ]{9,18}$", message = "Enter a phone number such as 077 123 4567") String phone,
        @NotNull(message = "Choose a role") Role role,
        @NotNull(message = "Choose email or WhatsApp") InviteMethod sendBy) {
}
