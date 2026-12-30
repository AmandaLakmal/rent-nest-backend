package com.rentnest.rentnest.integration.ai;

import com.rentnest.rentnest.config.AiProperties;
import com.rentnest.rentnest.exception.AiUnavailableException;
import java.lang.reflect.RecordComponent;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The free Gemini API, for development with dummy data only. {@link AiConfig} never uses it in production. */
@Slf4j
public class GeminiAiClient implements AiClient {
    private static final String ADDRESS = "https://generativelanguage.googleapis.com";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration TIMEOUT = Duration.ofSeconds(25);
    private static final Duration BUSY_WAIT = Duration.ofSeconds(1);
    private static final int MAX_TOKENS = 8000;

    private final JsonMapper json;
    private final String model;
    private final RestClient client;

    public GeminiAiClient(AiProperties properties, JsonMapper json) {
        this(properties, json, ADDRESS);
    }

    /** @param address tests use their own */
    GeminiAiClient(AiProperties properties, JsonMapper json, String address) {
        this.json = json;
        this.model = properties.geminiModel();
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(CONNECT_TIMEOUT);
        requests.setReadTimeout(TIMEOUT);
        this.client = RestClient.builder().baseUrl(address).requestFactory(requests)
                .defaultHeader("x-goog-api-key", properties.geminiApiKey().trim()).build();
    }

    @Override
    public boolean isReady() {
        return true;
    }

    @Override
    public <T> T ask(String instructions, Map<String, ?> information, Class<T> answerType) {
        Map<String, Object> request = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", instructions))),
                "contents", List.of(Map.of("role", "user",
                        "parts", List.of(Map.of("text", json.writeValueAsString(information))))),
                "generationConfig", Map.of(
                        "maxOutputTokens", MAX_TOKENS,
                        "thinkingConfig", Map.of("thinkingLevel", "LOW"),
                        "responseMimeType", "application/json",
                        "responseJsonSchema", schema(answerType)));
        try {
            byte[] body = sendWithRetry(json.writeValueAsBytes(request));
            // There is no candidate when a safety filter refuses the question.
            JsonNode candidate = json.readTree(body == null ? new byte[0] : body).path("candidates").path(0);
            String reason = candidate.path("finishReason").asString("none");
            if (!"STOP".equals(reason)) {
                log.warn("The AI stopped without an answer: {}", reason);
                throw unavailable(null);
            }
            StringBuilder text = new StringBuilder();
            for (JsonNode part : candidate.path("content").path("parts")) {
                if (!part.path("thought").asBoolean(false)) {
                    text.append(part.path("text").asString(""));
                }
            }
            T answer = json.readValue(text.toString(), answerType);
            if (answer == null) {
                throw unavailable(null);
            }
            return answer;
        } catch (RestClientResponseException e) {
            // 429 means that the free limit is used up. The message can repeat the request, so it is not logged.
            log.warn("The AI could not be used: status {}", e.getStatusCode().value());
            throw unavailable(e);
        } catch (RestClientException | JacksonException e) {
            log.warn("The AI could not be used: {}", e.getClass().getSimpleName());
            throw unavailable(e);
        }
    }

    /** The free service is often busy for a moment, so a 503 gets one more try. Other problems do not. */
    private byte[] sendWithRetry(byte[] request) {
        try {
            return send(request);
        } catch (HttpServerErrorException.ServiceUnavailable busy) {
            log.info("The AI is busy. Trying one more time");
            try {
                Thread.sleep(BUSY_WAIT.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw busy;
            }
            return send(request);
        }
    }

    private byte[] send(byte[] request) {
        return client.post().uri("/v1beta/models/{model}:generateContent", model)
                .contentType(MediaType.APPLICATION_JSON).body(request)
                .retrieve().body(byte[].class);
    }

    /** Describes a record of texts, yes/no values and enums. */
    private static Map<String, Object> schema(Class<?> type) {
        Map<String, Object> parts = new LinkedHashMap<>();
        for (RecordComponent part : type.getRecordComponents()) {
            parts.put(part.getName(), partSchema(part.getType()));
        }
        return Map.of("type", "object", "properties", parts, "required", new ArrayList<>(parts.keySet()));
    }

    private static Map<String, Object> partSchema(Class<?> type) {
        if (type == String.class) {
            return Map.of("type", "string");
        }
        if (type == boolean.class) {
            return Map.of("type", "boolean");
        }
        if (type.isEnum()) {
            return Map.of("type", "string", "enum",
                    Arrays.stream(type.getEnumConstants()).map(value -> ((Enum<?>) value).name()).toList());
        }
        throw new IllegalArgumentException("Not supported in an AI answer: " + type);
    }

    private static AiUnavailableException unavailable(Throwable cause) {
        return new AiUnavailableException("The AI helper is not available now. Please try again later", cause);
    }
}
