package com.rentnest.rentnest.config;

import com.rentnest.rentnest.security.ActiveUserFilter;
import com.rentnest.rentnest.security.CompanyAddressFilter;
import com.rentnest.rentnest.security.JsonErrorWriter;
import com.rentnest.rentnest.security.RateLimitFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    /** Pages may load code and data only from RentNest. Forms may also go to PayHere. */
    private static final String PAGE_RULES = "default-src 'self'; img-src 'self' data: blob:;"
            + " style-src 'self' 'unsafe-inline'; font-src 'self' data:; form-action 'self' https://*.payhere.lk;"
            + " base-uri 'self'; frame-ancestors 'none'";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AppProperties properties, Environment environment,
            SecurityContextRepository contexts, JsonErrorWriter errors, RateLimitFilter rateLimitFilter,
            ActiveUserFilter activeUserFilter, CompanyAddressFilter companyAddressFilter) throws Exception {
        CookieCsrfTokenRepository csrfCookie = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfCookie.setCookieCustomizer(cookie -> {
            cookie.sameSite("Lax").path("/").secure(environment.acceptsProfiles(Profiles.of("prod")));
            if (properties.hasDomain()) {
                cookie.domain(properties.appDomain());
            }
        });

        return http
                .headers(headers -> headers
                        .contentSecurityPolicy(rules -> rules.policyDirectives(PAGE_RULES))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfCookie)
                        // PayHere cannot send our token. PaymentService checks its signature instead.
                        .ignoringRequestMatchers("/api/public/payments/payhere/notify"))
                .securityContext(context -> context.securityContextRepository(contexts))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/public/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/logout",
                                "/api/auth/link", "/api/auth/accept-invite", "/api/auth/forgot-password",
                                "/api/auth/reset-password").permitAll()
                        .requestMatchers("/api/auth/**", "/api/me/**").authenticated()
                        .requestMatchers("/api/owner/**").hasRole("SYSTEM_OWNER")
                        // Everything else belongs to a company, so the system owner is refused.
                        .requestMatchers("/api/**").hasAnyRole("COMPANY_ADMIN", "PROPERTY_MANAGER", "LANDLORD",
                                "TENANT", "WORKER")
                        .anyRequest().permitAll())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, e) ->
                                errors.write(response, 401, "Please log in"))
                        .accessDeniedHandler((request, response, e) ->
                                errors.write(response, 403, "You do not have permission to do this")))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .addFilterBefore(rateLimitFilter, CsrfFilter.class)
                .addFilterBefore(activeUserFilter, AuthorizationFilter.class)
                .addFilterBefore(companyAddressFilter, AuthorizationFilter.class)
                .build();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /** Login goes through AuthService. This stops Spring creating its own default user. */
    @Bean
    UserDetailsService noDefaultUser() {
        return name -> {
            throw new UsernameNotFoundException("Not used");
        };
    }
}
