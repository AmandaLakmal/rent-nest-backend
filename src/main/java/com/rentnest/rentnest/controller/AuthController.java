package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.auth.AccountLinkRequest;
import com.rentnest.rentnest.dto.auth.AccountLinkResponse;
import com.rentnest.rentnest.dto.auth.CurrentUserResponse;
import com.rentnest.rentnest.dto.auth.ForgotPasswordRequest;
import com.rentnest.rentnest.dto.auth.LoginRequest;
import com.rentnest.rentnest.dto.auth.NewPasswordRequest;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.SessionLogin;
import com.rentnest.rentnest.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final SessionLogin sessionLogin;
    private final CurrentUserProvider currentUser;

    @PostMapping("/login")
    public CurrentUserResponse login(@Valid @RequestBody LoginRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        CurrentUser user = authService.login(body);
        sessionLogin.start(user, request, response);
        return authService.me(user);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        sessionLogin.end(request);
    }

    @GetMapping("/me")
    public CurrentUserResponse me() {
        return authService.me(currentUser.get());
    }

    @PostMapping("/link")
    public AccountLinkResponse findLink(@Valid @RequestBody AccountLinkRequest body) {
        return authService.findLink(body);
    }

    @PostMapping("/accept-invite")
    public CurrentUserResponse acceptInvite(@Valid @RequestBody NewPasswordRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        CurrentUser user = authService.acceptInvite(body);
        sessionLogin.start(user, request, response);
        return authService.me(user);
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest body) {
        authService.forgotPassword(body.email());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody NewPasswordRequest body) {
        authService.resetPassword(body);
    }
}
