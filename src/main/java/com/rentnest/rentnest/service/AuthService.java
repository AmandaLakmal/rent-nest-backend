package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.auth.CurrentUserResponse;
import com.rentnest.rentnest.dto.auth.LoginRequest;
import com.rentnest.rentnest.dto.auth.NewPasswordRequest;
import com.rentnest.rentnest.security.CurrentUser;

public interface AuthService {
    CurrentUser login(LoginRequest request);

    CurrentUserResponse me(CurrentUser user);

    CurrentUser acceptInvite(NewPasswordRequest request);

    /** Does the same for an unknown email, so nobody can find out who has an account. */
    void forgotPassword(String email);

    void resetPassword(NewPasswordRequest request);
}
