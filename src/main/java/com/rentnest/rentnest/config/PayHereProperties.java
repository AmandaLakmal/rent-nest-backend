package com.rentnest.rentnest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Empty until the owner has a PayHere account. Online payment stays hidden until then. */
@ConfigurationProperties("payhere")
public record PayHereProperties(String merchantId, String merchantSecret, String checkoutUrl) {
    public boolean isReady() {
        return merchantId != null && !merchantId.isBlank() && merchantSecret != null && !merchantSecret.isBlank();
    }

    /** Keeps the secret out of logs. */
    @Override
    public String toString() {
        return "PayHereProperties[ready=" + isReady() + "]";
    }
}
