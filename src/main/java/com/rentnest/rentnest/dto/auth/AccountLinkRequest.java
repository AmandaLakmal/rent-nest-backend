package com.rentnest.rentnest.dto.auth;

import com.rentnest.rentnest.entity.enums.TokenType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The token is in the body, not in the address, so it is not written to logs. */
public record AccountLinkRequest(
        @NotBlank(message = "This link is not complete") @Size(max = 200, message = "This link is not valid") String token,
        @NotNull(message = "This link is not valid") TokenType type) {
}
