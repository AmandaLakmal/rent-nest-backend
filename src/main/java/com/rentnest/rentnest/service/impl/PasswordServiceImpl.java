package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.service.PasswordService;
import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class PasswordServiceImpl implements PasswordService {
    /** BCrypt cannot use more than this. */
    private static final int MAX_BYTES = 72;

    private final PasswordEncoder encoder;
    private final String unusedHash;

    public PasswordServiceImpl(PasswordEncoder encoder) {
        this.encoder = encoder;
        this.unusedHash = encoder.encode("no account");
    }

    @Override
    public String hash(String password) {
        if (tooLong(password)) {
            throw new InvalidFieldException("password", "This password is too long");
        }
        return encoder.encode(password);
    }

    @Override
    public boolean matches(String password, String hash) {
        boolean same = encoder.matches(tooLong(password) ? "" : password, hash == null ? unusedHash : hash);
        return same && hash != null && !tooLong(password);
    }

    private static boolean tooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
    }
}
