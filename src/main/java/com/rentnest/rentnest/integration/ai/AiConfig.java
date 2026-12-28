package com.rentnest.rentnest.integration.ai;

import com.rentnest.rentnest.config.AiProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import tools.jackson.databind.json.JsonMapper;

/** Claude is used when it has a key. The free Gemini API is only for development with dummy data. */
@Slf4j
@Configuration
public class AiConfig {
    @Bean
    AiClient aiClient(AiProperties properties, JsonMapper json, Environment environment) {
        if (properties.isReady() || !properties.hasGemini()) {
            return new ClaudeAiClient(properties, json);
        }
        // Google may keep and read free requests, so customer data must never go there.
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            log.warn("GEMINI_API_KEY is ignored in production. Set ANTHROPIC_API_KEY to switch on the AI features");
            return new ClaudeAiClient(properties, json);
        }
        log.info("The AI features use the free Gemini API. Use dummy data only");
        return new GeminiAiClient(properties, json);
    }
}
