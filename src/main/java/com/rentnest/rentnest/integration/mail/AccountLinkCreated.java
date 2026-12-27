package com.rentnest.rentnest.integration.mail;

import com.rentnest.rentnest.entity.enums.TokenType;

/** The token is secret. It is only for the email and must never be logged or stored. */
public record AccountLinkCreated(String email, String fullName, String companyName, TokenType type, String token) {
}
