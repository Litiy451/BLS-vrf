package com.example.vrfnode.dto;

public record HealthResponse(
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
