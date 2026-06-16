package com.example.coordinator.dto;

import java.time.Instant;

public record ErrorResponse(
        String errorType,
        String message,
        int status,
        Instant timestamp
) {
}
