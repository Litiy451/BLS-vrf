package com.example.coordinator.dto;

import com.example.coordinator.model.CoordinatorMode;

import java.util.List;

public record VrfResponse(
        String input,
        String vrfValue,
        String aggregateProof,
        boolean proofValid,
        String nodeId,
        List<String> participantNodeIds,
        String scheme,
        int threshold,
        int sharesCollected,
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
        CoordinatorMode mode,
        boolean success,
        int retryCount,
        int nodesContacted,
        long transferredBytes,
        int proofSizeBytes,
        String errorType
) {
}
