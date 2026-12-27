package com.rentnest.rentnest.service;

import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.TokenType;

/** One-time links for invites and password resets. */
public interface AccountLinkService {
    /** Cancels older links of the same type, and emails a new one. */
    void send(User user, TokenType type);

    /** Uses up a link and returns its user, or refuses a link that is wrong, old or already used. */
    User use(String token, TokenType type);
}
