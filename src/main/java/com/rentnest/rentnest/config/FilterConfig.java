package com.rentnest.rentnest.config;

import com.rentnest.rentnest.security.ActiveUserFilter;
import com.rentnest.rentnest.security.CompanyAddressFilter;
import com.rentnest.rentnest.security.RateLimitFilter;
import jakarta.servlet.Filter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** These filters belong to the security chain only, so Spring Boot must not add them a second time. */
@Configuration
public class FilterConfig {
    @Bean
    FilterRegistrationBean<ActiveUserFilter> activeUserRegistration(ActiveUserFilter filter) {
        return securityChainOnly(filter);
    }

    @Bean
    FilterRegistrationBean<CompanyAddressFilter> companyAddressRegistration(CompanyAddressFilter filter) {
        return securityChainOnly(filter);
    }

    @Bean
    FilterRegistrationBean<RateLimitFilter> rateLimitRegistration(RateLimitFilter filter) {
        return securityChainOnly(filter);
    }

    private static <T extends Filter> FilterRegistrationBean<T> securityChainOnly(T filter) {
        FilterRegistrationBean<T> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
