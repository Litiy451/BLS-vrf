package com.example.coordinator.service;

import com.example.coordinator.dto.MetricRecordResponse;
import com.example.coordinator.dto.MetricsSummaryResponse;
import com.example.coordinator.model.RequestMetric;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class MetricsService {

    private static final int MAX_METRICS = 1000;
    private final List<RequestMetric> metrics = new ArrayList<>();

    public synchronized String nextRequestId() {
        return UUID.randomUUID().toString();
    }

    public synchronized void record(RequestMetric metric) {
        metrics.add(metric);
        if (metrics.size() > MAX_METRICS) {
            metrics.remove(0);
        }
    }

    public synchronized void clear() {
        metrics.clear();
    }

    public synchronized List<MetricRecordResponse> recent(int limit) {
        int size = metrics.size();
        int fromIndex = Math.max(0, size - limit);
        List<RequestMetric> slice = metrics.subList(fromIndex, size);
        List<MetricRecordResponse> result = new ArrayList<>(slice.size());

        for (int i = slice.size() - 1; i >= 0; i--) {
            RequestMetric m = slice.get(i);
            result.add(new MetricRecordResponse(
                    m.requestId(),
                    m.timestamp().toString(),
                    m.mode(),
                    m.input(),
                    m.selectedNode(),
                    m.successfulNode(),
                    m.success(),
                    m.errorType(),
                    m.latencyMs(),
                    m.generationTimeMs(),
                    m.assemblyTimeMs(),
                    m.verificationTimeMs(),
                    m.generationComplexityMs(),
                    m.assemblyComplexityMs(),
                    m.verificationComplexityMs(),
                    m.shareVerificationComplexityMs(),
                    m.aggregateVerificationComplexityMs(),
                    m.cryptoComplexityMs(),
                    m.generationOperationCount(),
                    m.shareVerificationOperationCount(),
                    m.assemblyOperationCount(),
                    m.aggregateVerificationOperationCount(),
                    m.cryptoOperationCount(),
                    m.individualProofBytes(),
                    m.aggregateProofBytes(),
                    m.verificationStrategy(),
                    m.retryCount(),
                    m.nodesContacted(),
                    m.threshold(),
                    m.sharesCollected(),
                    m.transferredBytes()
            ));
        }
        return result;
    }

    public synchronized MetricsSummaryResponse summary() {
        if (metrics.isEmpty()) {
            return new MetricsSummaryResponse(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }

        long total = metrics.size();
        long success = metrics.stream().filter(RequestMetric::success).count();
        long failed = total - success;

        List<Long> latencies = metrics.stream()
                .map(RequestMetric::latencyMs)
                .sorted(Comparator.naturalOrder())
                .toList();

        long minLatency = latencies.get(0);
        long maxLatency = latencies.get(latencies.size() - 1);
        double avgLatency = latencies.stream().mapToLong(Long::longValue).average().orElse(0);

        double p95 = percentile(latencies, 95);
        double p99 = percentile(latencies, 99);
        double avgGenerationComplexityMs = metrics.stream()
                .mapToLong(RequestMetric::generationComplexityMs)
                .average()
                .orElse(0);
        double avgAssemblyComplexityMs = metrics.stream()
                .mapToLong(RequestMetric::assemblyComplexityMs)
                .average()
                .orElse(0);
        double avgVerificationComplexityMs = metrics.stream()
                .mapToLong(RequestMetric::verificationComplexityMs)
                .average()
                .orElse(0);
        double avgShareVerificationComplexityMs = metrics.stream()
                .mapToLong(RequestMetric::shareVerificationComplexityMs)
                .average()
                .orElse(0);
        double avgAggregateVerificationComplexityMs = metrics.stream()
                .mapToLong(RequestMetric::aggregateVerificationComplexityMs)
                .average()
                .orElse(0);
        double avgCryptoComplexityMs = metrics.stream()
                .mapToLong(RequestMetric::cryptoComplexityMs)
                .average()
                .orElse(0);
        double avgCryptoOperationCount = metrics.stream()
                .mapToLong(RequestMetric::cryptoOperationCount)
                .average()
                .orElse(0);
        double avgIndividualProofBytes = metrics.stream()
                .mapToLong(RequestMetric::individualProofBytes)
                .average()
                .orElse(0);
        double avgAggregateProofBytes = metrics.stream()
                .mapToLong(RequestMetric::aggregateProofBytes)
                .average()
                .orElse(0);

        Instant first = metrics.get(0).timestamp();
        Instant last = metrics.get(metrics.size() - 1).timestamp();
        double durationSec = Math.max(1e-6, Duration.between(first, last).toMillis() / 1000.0);
        double throughput = total / durationSec;

        double avgRetries = metrics.stream().mapToInt(RequestMetric::retryCount).average().orElse(0);
        double avgNodesContacted = metrics.stream().mapToInt(RequestMetric::nodesContacted).average().orElse(0);
        double avgSharesCollected = metrics.stream().mapToInt(RequestMetric::sharesCollected).average().orElse(0);
        double avgTransferredBytes = metrics.stream().mapToLong(RequestMetric::transferredBytes).average().orElse(0);

        double successRate = (success * 100.0) / total;
        double errorRate = (failed * 100.0) / total;

        return new MetricsSummaryResponse(
                total,
                success,
                failed,
                successRate,
                errorRate,
                avgLatency,
                avgGenerationComplexityMs,
                avgAssemblyComplexityMs,
                avgVerificationComplexityMs,
                avgShareVerificationComplexityMs,
                avgAggregateVerificationComplexityMs,
                avgCryptoComplexityMs,
                avgCryptoOperationCount,
                avgIndividualProofBytes,
                avgAggregateProofBytes,
                p95,
                p99,
                minLatency,
                maxLatency,
                throughput,
                avgRetries,
                avgNodesContacted,
                avgSharesCollected,
                avgTransferredBytes
        );
    }

    private double percentile(List<Long> sorted, int percentile) {
        if (sorted.isEmpty()) {
            return 0;
        }
        int index = (int) Math.ceil((percentile / 100.0) * sorted.size()) - 1;
        int bounded = Math.max(0, Math.min(index, sorted.size() - 1));
        return sorted.get(bounded);
    }
}
