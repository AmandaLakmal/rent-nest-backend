package com.rentnest.rentnest.dto.ai;

/**
 * @param answered false when the lease does not say it
 * @param quote the exact words of the lease
 * @param source where the words are, such as "Clause 3"
 */
public record LeaseAnswerResponse(boolean answered, String answer, String quote, String source) {
}
