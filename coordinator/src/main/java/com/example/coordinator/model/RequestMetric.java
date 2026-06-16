package com.example.coordinator.model;

import java.time.Instant;

public record RequestMetric(
        String requestId,
        Instant timestamp,
        String mode,
        String input,
        String selectedNode,
        String successfulNode,
        boolean success,
        String errorType,
        long startTimeMs,
        long endTimeMs,
        long latencyMs,
        long generationTimeMs,
        long assemblyTimeMs,
        long verificationTimeMs,
        long generationComplexityMs,
        long assemblyComplexityMs,
        long verificationComplexityMs,
        long shareVerificationComplexityMs,
        long aggregateVerificationComplexityMs,
        long cryptoComplexityMs,
        long generationOperationCount,
        long shareVerificationOperationCount,
        long assemblyOperationCount,
        long aggregateVerificationOperationCount,
        long cryptoOperationCount,
        long individualProofBytes,
        long aggregateProofBytes,
        String verificationStrategy,
        int retryCount,
        int nodesContacted,
        int threshold,
        int sharesCollected,
        long transferredBytes
) {
}
