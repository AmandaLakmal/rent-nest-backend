package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.auth.CurrentUserResponse;
import com.rentnest.rentnest.dto.company.CompanySignUpRequest;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.SessionLogin;
import com.rentnest.rentnest.service.AuthService;
import com.rentnest.rentnest.service.CompanyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicController {
    private final CompanyService companyService;
    private final AuthService authService;
    private final SessionLogin sessionLogin;

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }

    @PostMapping("/companies")
    @ResponseStatus(HttpStatus.CREATED)
    public CurrentUserResponse signUp(@Valid @RequestBody CompanySignUpRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        CurrentUser admin = companyService.signUp(body);
        sessionLogin.start(admin, request, response);
        return authService.me(admin);
    }
}
