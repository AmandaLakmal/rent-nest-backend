package com.rentnest.rentnest.service;

import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.TokenType;

/** One-time links for invites and password resets. */
public interface AccountLinkService {
    /** Cancels older links of the same type, and emails a new one. */
    void send(User user, TokenType type);

    /** Cancels older links of the same type, and returns a new one that the caller must deliver. Never log it. */
    String create(User user, TokenType type);

    /** Returns the user of a working link without using it up, or refuses the link. */
    User find(String token, TokenType type);

    /** Uses up a link and returns its user, or refuses a link that is wrong, old or already used. */
    User use(String token, TokenType type);
}
