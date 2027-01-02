package com.rentnest.rentnest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The AI features stay hidden until there is a key.
 *
 * @param apiKey key for Claude
 * @param dailyLimit most calls of all users together in one day
 * @param geminiApiKey key for the free Gemini API. It is never used in production
 */
@ConfigurationProperties("ai")
public record AiProperties(String apiKey, String model, String geminiApiKey, String geminiModel, int dailyLimit) {
    public boolean isReady() {
        return apiKey != null && !apiKey.isBlank();
    }

    public boolean hasGemini() {
        return geminiApiKey != null && !geminiApiKey.isBlank();
    }

    /** Keeps the keys out of logs. */
    @Override
    public String toString() {
        return "AiProperties[ready=" + isReady() + ", model=" + model
                + ", gemini=" + hasGemini() + ", geminiModel=" + geminiModel + "]";
    }
}
