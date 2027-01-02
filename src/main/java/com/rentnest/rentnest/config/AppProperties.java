package com.rentnest.rentnest.config;

import com.rentnest.rentnest.entity.enums.TokenType;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param appDomain main domain, or empty in development, where there are no subdomains */
@ConfigurationProperties("rentnest")
public record AppProperties(String appDomain, String siteUrl, boolean logEmails, String uploadDir, long companyStorageMb) {
    public boolean hasDomain() {
        return appDomain != null && !appDomain.isBlank();
    }

    /** The token comes after '#', so it is not sent to servers or saved in their logs. */
    public String accountLink(TokenType type, String token) {
        return siteUrl + (type == TokenType.INVITE ? "/accept-invite" : "/reset-password") + "#token=" + token;
    }

    /** Where the users of one company work. In development everyone uses the same address. */
    public String portalUrl(String subdomain) {
        return hasDomain() ? "https://%s.%s".formatted(subdomain, appDomain) : siteUrl;
    }
}
