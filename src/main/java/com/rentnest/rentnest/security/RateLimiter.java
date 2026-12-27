package com.rentnest.rentnest.security;

import com.rentnest.rentnest.exception.TooManyAttemptsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Counts attempts in memory. This is enough for one server. */
@Component
@RequiredArgsConstructor
public class RateLimiter {
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int CLEAN_ABOVE = 10_000;

    private final Clock clock;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    /** Counts one attempt, and refuses it when there were already {@code limit} in 15 minutes. */
    public void check(String key, int limit) {
        Instant now = clock.instant();
        if (attempts.size() > CLEAN_ABOVE) {
            attempts.values().removeIf(a -> a.isOver(now));
        }
        Attempts result = attempts.compute(key, (k, old) ->
                old == null || old.isOver(now) ? new Attempts(now, 1) : new Attempts(old.start(), old.count() + 1));
        if (result.count() > limit) {
            throw new TooManyAttemptsException();
        }
    }

    public void reset(String key) {
        attempts.remove(key);
    }

    private record Attempts(Instant start, int count) {
        boolean isOver(Instant now) {
            return start.plus(WINDOW).isBefore(now);
        }
    }
}
