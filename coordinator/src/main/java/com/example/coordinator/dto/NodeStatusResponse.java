package com.example.coordinator.dto;

public record NodeStatusResponse(
        String nodeId,
        String url,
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
