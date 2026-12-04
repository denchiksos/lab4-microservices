package com.lab4.order.common.error;

import java.time.Instant;
import java.util.Map;

public record ProblemDetails(
        String type,
        String title,
        int status,
        String detail,
        String instance,
        Instant timestamp,
        Map<String, Object> extensions
) {
    public static ProblemDetails of(int status, String title, String detail, String instance) {
        return new ProblemDetails(
                "about:blank", title, status, detail, instance,
                Instant.now(), Map.of());
    }
}