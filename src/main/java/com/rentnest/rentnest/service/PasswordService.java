package com.rentnest.rentnest.service;

public interface PasswordService {
    /** Checks the password rules and returns the hash to store. */
    String hash(String password);

    /** Takes the same time when there is no hash, so a missing account cannot be noticed. */
    boolean matches(String password, String hash);
}
