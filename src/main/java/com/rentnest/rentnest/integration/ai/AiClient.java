package com.rentnest.rentnest.integration.ai;

import java.util.Map;

/** One question to the AI, with an answer in a fixed shape. Never call it inside a database transaction. */
public interface AiClient {
    boolean isReady();

    /**
     * @param instructions our own rules
     * @param information text written by users. It is sent as data, never as instructions
     * @throws AiUnavailableException when there is no usable answer
     */
    <T> T ask(String instructions, Map<String, ?> information, Class<T> answerType);
}
