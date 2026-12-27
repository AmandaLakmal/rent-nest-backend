package com.rentnest.rentnest.dto.common;

import java.util.Map;

public record ErrorResponse(int status, String message, Map<String, String> fields) {
    public ErrorResponse(int status, String message) {
        this(status, message, Map.of());
    }
}
