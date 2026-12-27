package com.rentnest.rentnest.security;

import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Reads the user on every API request, so deactivation, a new role or a new password works at once. */
@Component
@RequiredArgsConstructor
public class ActiveUserFilter extends OncePerRequestFilter {
    private final CurrentUserProvider currentUser;
    private final UserRepository userRepository;
    private final SessionLogin sessionLogin;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<CurrentUser> found = currentUser.find();
        if (found.isPresent()) {
            CurrentUser session = found.get();
            Optional<User> user = userRepository.findByIdAndCompanyId(session.id(), session.companyId())
                    .filter(User::isActive)
                    .filter(u -> u.getSessionVersion() == session.sessionVersion());
            if (user.isEmpty()) {
                sessionLogin.end(request);
            } else if (user.get().getRole() != session.role()) {
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(SessionLogin.authentication(session.withRole(user.get().getRole())));
                SecurityContextHolder.setContext(context);
            }
        }
        chain.doFilter(request, response);
    }
}
