package com.rentnest.rentnest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param appDomain main domain, or empty in development, where there are no subdomains */
@ConfigurationProperties("rentnest")
public record AppProperties(String appDomain, String siteUrl, boolean logEmails, String uploadDir) {
    public boolean hasDomain() {
        return appDomain != null && !appDomain.isBlank();
    }

    /** Where the users of one company work. In development everyone uses the same address. */
    public String portalUrl(String subdomain) {
        return hasDomain() ? "https://%s.%s".formatted(subdomain, appDomain) : siteUrl;
    }
}
