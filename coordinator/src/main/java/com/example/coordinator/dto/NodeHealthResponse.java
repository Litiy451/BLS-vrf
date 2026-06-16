package com.example.coordinator.dto;

public record NodeHealthResponse(
        String nodeId,
        String status,
        boolean failed,
        long delayMs,
        boolean malicious,
        String attackType,
        double attackProbability,
        String publicKey,
        String scheme
) {
}
