package com.example.coordinator.dto;

public record NodeVrfResponse(
        String input,
        String share,
        String proof,
        String nodeId,
        String publicKey,
        String scheme,
        int shareSizeBytes,
        int responseSizeBytes,
        long generationOperationCount,
        long generationComplexityMs,
        long generationTimeMs
) {
}
