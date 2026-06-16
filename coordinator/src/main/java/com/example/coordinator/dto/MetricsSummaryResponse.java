package com.example.coordinator.dto;

public record MetricsSummaryResponse(
        long totalRequests,
        long successfulRequests,
        long failedRequests,
        double successRate,
        double errorRate,
        double averageLatencyMs,
        double averageGenerationComplexityMs,
        double averageAssemblyComplexityMs,
        double averageVerificationComplexityMs,
        double averageShareVerificationComplexityMs,
        double averageAggregateVerificationComplexityMs,
        double averageCryptoComplexityMs,
        double averageCryptoOperationCount,
        double averageIndividualProofBytes,
        double averageAggregateProofBytes,
        double p95LatencyMs,
        double p99LatencyMs,
        long minLatencyMs,
        long maxLatencyMs,
        double throughputRps,
        double averageRetries,
        double averageNodesContacted,
        double averageSharesCollected,
        double averageTransferredBytes
) {
}
