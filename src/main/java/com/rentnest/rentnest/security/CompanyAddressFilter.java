package com.rentnest.rentnest.security;

import com.rentnest.rentnest.config.AppProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** On company.domain, a logged-in user must belong to that company. */
@Component
@RequiredArgsConstructor
public class CompanyAddressFilter extends OncePerRequestFilter {
    private final AppProperties properties;
    private final CurrentUserProvider currentUser;
    private final JsonErrorWriter errors;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !properties.hasDomain() || !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<CurrentUser> user = currentUser.find();
        if (user.isPresent() && !allowed(request.getServerName().toLowerCase(Locale.ROOT), user.get())) {
            errors.write(response, 403, "This address belongs to another company");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean allowed(String host, CurrentUser user) {
        String domain = properties.appDomain().toLowerCase(Locale.ROOT);
        if (host.equals(domain)) {
            return true;
        }
        if (!host.endsWith("." + domain)) {
            return false;
        }
        String subdomain = host.substring(0, host.length() - domain.length() - 1);
        return ReservedSubdomains.contains(subdomain) || subdomain.equals(user.subdomain());
    }
}
