package com.rentnest.rentnest.entity.enums;

import java.time.Duration;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TokenType {
    INVITE(Duration.ofDays(7)),
    PASSWORD_RESET(Duration.ofHours(1));

    private final Duration lifetime;
}
