package com.rentnest.rentnest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param apiKey empty until the owner has an Anthropic account. The AI features stay hidden until then */
@ConfigurationProperties("ai")
public record AiProperties(String apiKey, String model) {
    public boolean isReady() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** Keeps the key out of logs. */
    @Override
    public String toString() {
        return "AiProperties[ready=" + isReady() + ", model=" + model + "]";
    }
}
