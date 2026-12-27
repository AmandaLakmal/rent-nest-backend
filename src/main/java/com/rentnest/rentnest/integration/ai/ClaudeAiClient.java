package com.rentnest.rentnest.integration.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.rentnest.rentnest.config.AiProperties;
import com.rentnest.rentnest.exception.AiUnavailableException;
import java.time.Duration;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
public class ClaudeAiClient implements AiClient {
    private static final Duration TIMEOUT = Duration.ofSeconds(25);
    private static final long MAX_TOKENS = 8000;

    private final JsonMapper json;
    private final String model;
    /** Empty when there is no key. */
    private final AnthropicClient client;

    @Autowired
    public ClaudeAiClient(AiProperties properties, JsonMapper json) {
        this(properties, json, null);
    }

    /** @param address empty for the real service. Tests use their own */
    ClaudeAiClient(AiProperties properties, JsonMapper json, String address) {
        this.json = json;
        this.model = properties.model();
        // Somebody is waiting for the answer, so a slow call is not repeated.
        if (!properties.isReady()) {
            this.client = null;
            return;
        }
        AnthropicOkHttpClient.Builder builder =
                AnthropicOkHttpClient.builder().apiKey(properties.apiKey()).timeout(TIMEOUT).maxRetries(0);
        if (address != null) {
            builder.baseUrl(address);
        }
        this.client = builder.build();
    }

    @Override
    public boolean isReady() {
        return client != null;
    }

    @Override
    public <T> T ask(String instructions, Map<String, ?> information, Class<T> answerType) {
        if (client == null) {
            throw unavailable(null);
        }
        try {
            StructuredMessage<T> message = client.beta().messages().create(MessageCreateParams.builder()
                    .model(model)
                    .maxTokens(MAX_TOKENS)
                    .system(instructions)
                    // Another model answers when a safety filter refuses a harmless question by mistake.
                    .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                    .fallbacksDefault()
                    .addUserMessage(json.writeValueAsString(information))
                    .outputConfig(answerType, BetaOutputConfig.Effort.LOW)
                    .build());
            BetaStopReason reason = message.stopReason().orElse(null);
            if (!BetaStopReason.END_TURN.equals(reason)) {
                log.warn("The AI stopped without an answer: {}", reason);
                throw unavailable(null);
            }
            return message.content().stream().flatMap(block -> block.text().stream())
                    .reduce((earlier, last) -> last).orElseThrow(() -> unavailable(null)).text();
        } catch (AnthropicException e) {
            // The message can repeat parts of the request, so only the type is logged.
            log.warn("The AI could not be used: {}", e.getClass().getSimpleName());
            throw unavailable(e);
        }
    }

    private static AiUnavailableException unavailable(Throwable cause) {
        return new AiUnavailableException("The AI helper is not available now. Please try again later", cause);
    }
}
