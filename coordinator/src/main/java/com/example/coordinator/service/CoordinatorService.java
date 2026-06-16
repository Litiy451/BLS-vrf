package com.example.coordinator.service;

import com.example.coordinator.config.VrfNodesConfig;
import com.example.coordinator.dto.NodeVrfResponse;
import com.example.coordinator.dto.VrfRequest;
import com.example.coordinator.dto.VrfResponse;
import com.example.coordinator.exception.CoordinatorException;
import com.example.coordinator.model.CoordinatorMode;
import com.example.coordinator.model.ErrorType;
import com.example.coordinator.model.RequestMetric;
import com.example.coordinator.model.VerificationStrategy;
import com.example.coordinator.service.ProofVerificationService.AssemblyResult;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class CoordinatorService {

    private final NodeClientService nodeClientService;
    private final ProofVerificationService proofVerificationService;
    private final RoundRobinNodeSelector roundRobinNodeSelector;
    private final MetricsService metricsService;
    private final VrfNodesConfig vrfNodesConfig;
    private final CoordinatorSettingsService settingsService;

    public CoordinatorService(
            NodeClientService nodeClientService,
            ProofVerificationService proofVerificationService,
            RoundRobinNodeSelector roundRobinNodeSelector,
            MetricsService metricsService,
            VrfNodesConfig vrfNodesConfig,
            CoordinatorSettingsService settingsService
    ) {
        this.nodeClientService = nodeClientService;
        this.proofVerificationService = proofVerificationService;
        this.roundRobinNodeSelector = roundRobinNodeSelector;
        this.metricsService = metricsService;
        this.vrfNodesConfig = vrfNodesConfig;
        this.settingsService = settingsService;
    }

    public VrfResponse process(VrfRequest request) {
        String requestId = metricsService.nextRequestId();
        long startMs = System.currentTimeMillis();
        long started = System.nanoTime();

        String selectedNode = null;
        int threshold = Math.max(1, settingsService.threshold());

        try {
            threshold = effectiveThreshold();
            selectedNode = roundRobinNodeSelector.nextNodeUrl();
            applyDelay(settingsService.requestDelayMs(), settingsService.requestJitterMs());
            AttemptResult result = switch (request.mode()) {
                case NORMAL -> processNormal(selectedNode, request.input(), threshold);
                case RETRY -> processRetry(selectedNode, request.input(), threshold);
                case PARALLEL -> processParallel(selectedNode, request.input(), threshold);
            };

            long latencyMs = (System.nanoTime() - started) / 1_000_000;
            long endMs = System.currentTimeMillis();

            VrfResponse response = new VrfResponse(
                    request.input(),
                    result.vrfValue(),
                    result.aggregateProof(),
                    true,
                    String.join(",", result.participantNodeIds()),
                    result.participantNodeIds(),
                    vrfNodesConfig.schemeName(),
                    threshold,
                    result.sharesCollected(),
                    latencyMs,
                    result.generationTimeMs(),
                    result.assemblyTimeMs(),
                    result.verificationTimeMs(),
                    result.generationComplexityMs(),
                    result.assemblyComplexityMs(),
                    result.verificationComplexityMs(),
                    result.shareVerificationComplexityMs(),
                    result.aggregateVerificationComplexityMs(),
                    result.cryptoComplexityMs(),
                    result.generationOperationCount(),
                    result.shareVerificationOperationCount(),
                    result.assemblyOperationCount(),
                    result.aggregateVerificationOperationCount(),
                    result.cryptoOperationCount(),
                    result.individualProofBytes(),
                    result.aggregateProofBytes(),
                    result.verificationStrategy().name(),
                    request.mode(),
                    true,
                    result.retryCount(),
                    result.nodesContacted(),
                    result.transferredBytes(),
                    ProofVerificationService.AGGREGATE_PROOF_SIZE_BYTES,
                    null
            );

            metricsService.record(new RequestMetric(
                    requestId,
                    Instant.now(),
                    request.mode().name(),
                    request.input(),
                    selectedNode,
                    response.nodeId(),
                    true,
                    null,
                    startMs,
                    endMs,
                    latencyMs,
                    result.generationTimeMs(),
                    result.assemblyTimeMs(),
                    result.verificationTimeMs(),
                    result.generationComplexityMs(),
                    result.assemblyComplexityMs(),
                    result.verificationComplexityMs(),
                    result.shareVerificationComplexityMs(),
                    result.aggregateVerificationComplexityMs(),
                    result.cryptoComplexityMs(),
                    result.generationOperationCount(),
                    result.shareVerificationOperationCount(),
                    result.assemblyOperationCount(),
                    result.aggregateVerificationOperationCount(),
                    result.cryptoOperationCount(),
                    result.individualProofBytes(),
                    result.aggregateProofBytes(),
                    result.verificationStrategy().name(),
                    result.retryCount(),
                    result.nodesContacted(),
                    threshold,
                    result.sharesCollected(),
                    result.transferredBytes()
            ));

            return response;
        } catch (CoordinatorException ex) {
            long latencyMs = (System.nanoTime() - started) / 1_000_000;
            long endMs = System.currentTimeMillis();
            int nodesContacted = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.nodesContacted()
                    : request.mode() == CoordinatorMode.PARALLEL
                    ? Math.max(1, vrfNodesConfig.nodeUrls().size())
                    : 1;
            int retryCount = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.retryCount()
                    : 0;
            int sharesCollected = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.sharesCollected()
                    : 0;
            long transferredBytes = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.transferredBytes()
                    : 0;
            long generationComplexityMs = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.generationComplexityMs()
                    : 0;
            long assemblyComplexityMs = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.assemblyComplexityMs()
                    : 0;
            long verificationComplexityMs = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.verificationComplexityMs()
                    : 0;
            long shareVerificationComplexityMs = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.shareVerificationComplexityMs()
                    : 0;
            long aggregateVerificationComplexityMs = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.aggregateVerificationComplexityMs()
                    : 0;
            long cryptoComplexityMs = generationComplexityMs + assemblyComplexityMs + verificationComplexityMs;
            long generationOperationCount = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.generationOperationCount()
                    : 0;
            long shareVerificationOperationCount = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.shareVerificationOperationCount()
                    : 0;
            long assemblyOperationCount = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.assemblyOperationCount()
                    : 0;
            long aggregateVerificationOperationCount = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.aggregateVerificationOperationCount()
                    : 0;
            long cryptoOperationCount = generationOperationCount + shareVerificationOperationCount + assemblyOperationCount + aggregateVerificationOperationCount;
            long individualProofBytes = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.individualProofBytes()
                    : 0;
            long aggregateProofBytes = ex instanceof RequestFailedException requestFailedException
                    ? requestFailedException.aggregateProofBytes()
                    : 0;
            VerificationStrategy verificationStrategy = settingsService.verificationStrategy();

            metricsService.record(new RequestMetric(
                    requestId,
                    Instant.now(),
                    request.mode().name(),
                    request.input(),
                    selectedNode,
                    null,
                    false,
                    ex.getErrorType().name(),
                    startMs,
                    endMs,
                    latencyMs,
                    0,
                    0,
                    0,
                    generationComplexityMs,
                    assemblyComplexityMs,
                    verificationComplexityMs,
                    shareVerificationComplexityMs,
                    aggregateVerificationComplexityMs,
                    cryptoComplexityMs,
                    generationOperationCount,
                    shareVerificationOperationCount,
                    assemblyOperationCount,
                    aggregateVerificationOperationCount,
                    cryptoOperationCount,
                    individualProofBytes,
                    aggregateProofBytes,
                    verificationStrategy.name(),
                    retryCount,
                    nodesContacted,
                    threshold,
                    sharesCollected,
                    transferredBytes
            ));

            return new VrfResponse(
                    request.input(),
                    null,
                    null,
                    false,
                    null,
                    List.of(),
                    vrfNodesConfig.schemeName(),
                    threshold,
                    sharesCollected,
                    latencyMs,
                    0,
                    0,
                    0,
                    generationComplexityMs,
                    assemblyComplexityMs,
                    verificationComplexityMs,
                    shareVerificationComplexityMs,
                    aggregateVerificationComplexityMs,
                    cryptoComplexityMs,
                    generationOperationCount,
                    shareVerificationOperationCount,
                    assemblyOperationCount,
                    aggregateVerificationOperationCount,
                    cryptoOperationCount,
                    individualProofBytes,
                    aggregateProofBytes,
                    verificationStrategy.name(),
                    request.mode(),
                    false,
                    retryCount,
                    nodesContacted,
                    transferredBytes,
                    ProofVerificationService.AGGREGATE_PROOF_SIZE_BYTES,
                    ex.getErrorType().name()
            );
        }
    }

    private AttemptResult processNormal(String selectedNode, String input, int threshold) {
        List<String> nodes = orderedNodesFromSelection(selectedNode);
        ensureEnoughNodes(nodes, threshold);

        List<NodeVrfResponse> candidates = new ArrayList<>();
        CoordinatorException lastError = null;
        int nodesContacted = 0;

        List<String> committee = nodes.stream()
                .limit(threshold)
                .toList();

        for (String node : committee) {
            nodesContacted++;
            try {
                candidates.add(nodeClientService.evaluate(node, input));
            } catch (CoordinatorException ex) {
                lastError = ex;
            } finally {
                applyPerNodeOverhead(1);
            }
        }

        if (candidates.size() >= threshold) {
            return assembleOrThrow(input, candidates, 0, nodesContacted, threshold);
        }

        throw new RequestFailedException(
                ErrorType.THRESHOLD_NOT_REACHED,
                "NORMAL mode did not collect enough shares for threshold assembly",
                0,
                nodesContacted,
                candidates.size(),
                responseBytes(candidates),
                totalGenerationComplexity(candidates),
                0,
                0,
                lastError
        );
    }

    private AttemptResult processRetry(String selectedNode, String input, int threshold) {
        List<String> nodes = orderedNodesFromSelection(selectedNode);
        ensureEnoughNodes(nodes, threshold);

        List<NodeVrfResponse> candidates = new ArrayList<>();
        CoordinatorException lastError = null;
        int nodesContacted = 0;
        PreviousCost spentCost = PreviousCost.empty();

        for (String node : nodes) {
            nodesContacted++;
            try {
                if (isProbabilisticRetryFailure()) {
                    throw new CoordinatorException(
                            ErrorType.PROBABILISTIC_NODE_FAILURE,
                            "Probabilistic node failure before retry attempt"
                    );
                }

                candidates.add(nodeClientService.evaluate(node, input));
            } catch (CoordinatorException ex) {
                lastError = ex;
            } finally {
                applyPerNodeOverhead(1);
            }

            if (candidates.size() >= threshold) {
                try {
                    return assembleOrThrow(
                            input,
                            candidates,
                            retryCount(nodesContacted, threshold),
                            nodesContacted,
                            threshold,
                            spentCost
                    );
                } catch (RequestFailedException ex) {
                    if (ex.getErrorType() != ErrorType.INVALID_SHARE && ex.getErrorType() != ErrorType.INVALID_PROOF) {
                        throw ex;
                    }
                    lastError = ex;
                    List<NodeVrfResponse> validCandidates = proofVerificationService.validShares(input, candidates);
                    if (ex.getErrorType() == ErrorType.INVALID_SHARE) {
                        spentCost = ex.toPreviousCostReplacingGeneration(
                                spentCost.generationComplexityMs() + totalGenerationComplexity(candidates) - totalGenerationComplexity(validCandidates),
                                spentCost.generationOperationCount() + totalGenerationOperationCount(candidates) - totalGenerationOperationCount(validCandidates)
                        );
                        candidates = new ArrayList<>(validCandidates);
                    } else {
                        spentCost = ex.toPreviousCostReplacingGeneration(
                                spentCost.generationComplexityMs(),
                                spentCost.generationOperationCount()
                        );
                    }
                }
            }
        }

        if (candidates.size() >= threshold) {
            return assembleOrThrow(
                    input,
                    candidates,
                    retryCount(nodesContacted, threshold),
                    nodesContacted,
                    threshold,
                    spentCost
            );
        }

        throw new RequestFailedException(
                ErrorType.THRESHOLD_NOT_REACHED,
                "RETRY mode exhausted nodes before threshold assembly",
                retryCount(nodesContacted, threshold),
                nodesContacted,
                candidates.size(),
                responseBytes(candidates),
                spentCost.generationComplexityMs() + totalGenerationComplexity(candidates),
                spentCost.assemblyComplexityMs(),
                spentCost.verificationComplexityMs(),
                lastError
        );
    }

    private AttemptResult processParallel(String selectedNode, String input, int threshold) {
        List<String> nodes = orderedNodesFromSelection(selectedNode);
        ensureEnoughNodes(nodes, threshold);

        List<CompletableFuture<NodeVrfResponse>> futures = new ArrayList<>();
        for (String node : nodes) {
            futures.add(CompletableFuture.supplyAsync(() -> nodeClientService.evaluate(node, input)));
        }

        List<NodeVrfResponse> responses = new ArrayList<>();
        CoordinatorException lastError = null;
        for (CompletableFuture<NodeVrfResponse> future : futures) {
            try {
                responses.add(future.join());
            } catch (CompletionException ex) {
                Throwable cause = ex.getCause();
                if (cause instanceof CoordinatorException coordinatorException) {
                    lastError = coordinatorException;
                } else {
                    lastError = new CoordinatorException(ErrorType.INTERNAL_ERROR, "Parallel call failed", ex);
                }
            }
        }

        applyPerNodeOverhead(nodes.size());

        if (responses.size() < threshold) {
            throw new RequestFailedException(
                    ErrorType.THRESHOLD_NOT_REACHED,
                    "PARALLEL mode did not receive enough shares",
                    0,
                    nodes.size(),
                    responses.size(),
                    responseBytes(responses),
                    totalGenerationComplexity(responses),
                    0,
                    0,
                    lastError
            );
        }

        return assembleOrThrow(input, responses, retryCount(nodes.size(), threshold), nodes.size(), threshold);
    }

    private AttemptResult assembleOrThrow(
            String input,
            List<NodeVrfResponse> candidates,
            int retryCount,
            int nodesContacted,
            int threshold
    ) {
        return assembleOrThrow(input, candidates, retryCount, nodesContacted, threshold, PreviousCost.empty());
    }

    private AttemptResult assembleOrThrow(
            String input,
            List<NodeVrfResponse> candidates,
            int retryCount,
            int nodesContacted,
            int threshold,
            PreviousCost previousCost
    ) {
        VerificationStrategy strategy = settingsService.verificationStrategy();
        long currentAssemblyOperationCount = assemblyOperationCount(threshold);
        long currentAssemblyComplexityMs = assemblyComplexityMs(threshold);

        long assemblyStarted = System.nanoTime();
        AssemblyResult assembly = proofVerificationService.assemble(input, candidates, threshold, strategy);
        long currentShareVerificationOperationCount = shareVerificationOperationCount(assembly.shareVerificationCount());
        long currentAggregateVerificationOperationCount = aggregateVerificationOperationCount(assembly.aggregateVerificationCount());
        long currentShareVerificationComplexityMs = shareVerificationComplexityMs(assembly.shareVerificationCount());
        long currentAggregateVerificationComplexityMs = aggregateVerificationComplexityMs(assembly.aggregateVerificationCount());
        long currentVerificationComplexityMs = currentShareVerificationComplexityMs + currentAggregateVerificationComplexityMs;
        applyExactDelay(currentAssemblyComplexityMs);
        long assemblyTimeMs = (System.nanoTime() - assemblyStarted) / 1_000_000;

        long generationComplexityMs = previousCost.generationComplexityMs() + totalGenerationComplexity(candidates);
        long assemblyComplexityMs = previousCost.assemblyComplexityMs() + currentAssemblyComplexityMs;
        long shareVerificationComplexityMs = previousCost.shareVerificationComplexityMs() + currentShareVerificationComplexityMs;
        long aggregateVerificationComplexityMs = previousCost.aggregateVerificationComplexityMs() + currentAggregateVerificationComplexityMs;
        long verificationComplexityMs = shareVerificationComplexityMs + aggregateVerificationComplexityMs;
        long generationOperationCount = previousCost.generationOperationCount() + totalGenerationOperationCount(candidates);
        long shareVerificationOps = previousCost.shareVerificationOperationCount() + currentShareVerificationOperationCount;
        long assemblyOps = previousCost.assemblyOperationCount() + currentAssemblyOperationCount;
        long aggregateVerificationOps = previousCost.aggregateVerificationOperationCount() + currentAggregateVerificationOperationCount;
        long cryptoOperationCount = generationOperationCount + shareVerificationOps + assemblyOps + aggregateVerificationOps;

        if (!assembly.success()) {
            throw new RequestFailedException(
                    strategy == VerificationStrategy.AGGREGATE ? ErrorType.INVALID_PROOF : ErrorType.INVALID_SHARE,
                    "Threshold assembly failed after detecting inconsistent share material",
                    retryCount,
                    nodesContacted,
                    assembly.selectedShares().size(),
                    responseBytes(candidates),
                    generationComplexityMs,
                    assemblyComplexityMs,
                    verificationComplexityMs,
                    shareVerificationComplexityMs,
                    aggregateVerificationComplexityMs,
                    generationOperationCount,
                    shareVerificationOps,
                    assemblyOps,
                    aggregateVerificationOps,
                    individualProofBytes(threshold),
                    ProofVerificationService.AGGREGATE_PROOF_SIZE_BYTES,
                    null
            );
        }

        long verificationStarted = System.nanoTime();
        applyExactDelay(currentVerificationComplexityMs);
        long verificationTimeMs = (System.nanoTime() - verificationStarted) / 1_000_000;

        List<String> participantNodeIds = assembly.selectedShares().stream()
                .map(NodeVrfResponse::nodeId)
                .toList();

        return new AttemptResult(
                assembly.vrfValue(),
                assembly.aggregateProof(),
                participantNodeIds,
                candidates.stream().mapToLong(NodeVrfResponse::generationTimeMs).sum(),
                assemblyTimeMs,
                verificationTimeMs,
                generationComplexityMs,
                assemblyComplexityMs,
                verificationComplexityMs,
                shareVerificationComplexityMs,
                aggregateVerificationComplexityMs,
                generationComplexityMs + assemblyComplexityMs + verificationComplexityMs,
                generationOperationCount,
                shareVerificationOps,
                assemblyOps,
                aggregateVerificationOps,
                cryptoOperationCount,
                individualProofBytes(threshold),
                ProofVerificationService.AGGREGATE_PROOF_SIZE_BYTES,
                strategy,
                retryCount,
                nodesContacted,
                assembly.selectedShares().size(),
                responseBytes(candidates) + ProofVerificationService.AGGREGATE_PROOF_SIZE_BYTES + ProofVerificationService.RANDOM_VALUE_SIZE_BYTES
        );
    }

    private int effectiveThreshold() {
        int nodeCount = vrfNodesConfig.nodeUrls().size();
        int configuredThreshold = settingsService.threshold();
        if (nodeCount <= 0) {
            throw new CoordinatorException(ErrorType.ALL_NODES_FAILED, "No VRF nodes configured");
        }
        return Math.max(1, configuredThreshold);
    }

    private void ensureEnoughNodes(List<String> nodes, int threshold) {
        if (nodes.size() < threshold) {
            throw new RequestFailedException(
                    ErrorType.THRESHOLD_NOT_REACHED,
                    "Configured threshold is greater than the available node count",
                    0,
                    nodes.size(),
                    0,
                    0,
                    null
            );
        }
    }

    private boolean isProbabilisticRetryFailure() {
        double probability = settingsService.retryFailureProbability();
        return probability > 0.0 && ThreadLocalRandom.current().nextDouble() < probability;
    }

    private int retryCount(int nodesContacted, int threshold) {
        return Math.max(0, nodesContacted - threshold);
    }

    private long responseBytes(List<NodeVrfResponse> responses) {
        return responses.stream()
                .mapToLong(response -> response.responseSizeBytes() > 0
                        ? response.responseSizeBytes()
                        : ProofVerificationService.SHARE_SIZE_BYTES)
                .sum();
    }

    private long totalGenerationComplexity(List<NodeVrfResponse> responses) {
        return responses.stream()
                .mapToLong(NodeVrfResponse::generationComplexityMs)
                .sum();
    }

    private long totalGenerationOperationCount(List<NodeVrfResponse> responses) {
        return responses.stream()
                .mapToLong(NodeVrfResponse::generationOperationCount)
                .sum();
    }

    private long shareVerificationOperationCount(int shareCount) {
        return Math.max(0, shareCount) * 3L;
    }

    private long aggregateVerificationOperationCount(int verificationCount) {
        return Math.max(0, verificationCount) * 3L;
    }

    private long assemblyOperationCount(int threshold) {
        int t = Math.max(1, threshold);
        return t + t + Math.max(0, t - 1);
    }

    private long shareVerificationComplexityMs(int shareCount) {
        return Math.max(0, shareCount)
                * (settingsService.hashToCurveCostMs() + 2 * settingsService.pairingCostMs());
    }

    private long aggregateVerificationComplexityMs(int verificationCount) {
        return Math.max(0, verificationCount)
                * (settingsService.hashToCurveCostMs() + 2 * settingsService.pairingCostMs());
    }

    private long assemblyComplexityMs(int threshold) {
        int t = Math.max(1, threshold);
        return t * settingsService.interpolationCostMs()
                + t * settingsService.scalarMultiplicationCostMs()
                + Math.max(0, t - 1) * settingsService.g1AddCostMs();
    }

    private long individualProofBytes(int threshold) {
        return Math.max(1, threshold) * (long) ProofVerificationService.SHARE_SIZE_BYTES;
    }

    private void applyPerNodeOverhead(int nodesContacted) {
        applyDelay(settingsService.perNodeOverheadMs() * Math.max(0, nodesContacted), 0);
    }

    private void applyExactDelay(long delayMs) {
        applyDelay(delayMs, 0);
    }

    private void applyDelay(long baseDelayMs, long jitterMs) {
        long delay = baseDelayMs;
        if (jitterMs > 0) {
            delay += ThreadLocalRandom.current().nextLong(jitterMs + 1);
        }
        if (delay <= 0) {
            return;
        }
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CoordinatorException(ErrorType.INTERNAL_ERROR, "Interrupted while applying coordinator delay", e);
        }
    }

    private List<String> orderedNodesFromSelection(String selectedNode) {
        List<String> nodes = vrfNodesConfig.nodeUrls();
        if (nodes.isEmpty()) {
            return List.of();
        }

        int startIndex = nodes.indexOf(selectedNode);
        if (startIndex < 0) {
            return nodes;
        }

        List<String> ordered = new ArrayList<>(nodes.size());
        for (int i = 0; i < nodes.size(); i++) {
            ordered.add(nodes.get((startIndex + i) % nodes.size()));
        }
        return ordered;
    }

    private record AttemptResult(
            String vrfValue,
            String aggregateProof,
            List<String> participantNodeIds,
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
            VerificationStrategy verificationStrategy,
            int retryCount,
            int nodesContacted,
            int sharesCollected,
            long transferredBytes
    ) {
    }

    private record PreviousCost(
            long generationComplexityMs,
            long assemblyComplexityMs,
            long verificationComplexityMs,
            long shareVerificationComplexityMs,
            long aggregateVerificationComplexityMs,
            long generationOperationCount,
            long shareVerificationOperationCount,
            long assemblyOperationCount,
            long aggregateVerificationOperationCount,
            long individualProofBytes,
            long aggregateProofBytes
    ) {
        static PreviousCost empty() {
            return new PreviousCost(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }
    }

    private static class RequestFailedException extends CoordinatorException {

        private final int retryCount;
        private final int nodesContacted;
        private final int sharesCollected;
        private final long transferredBytes;
        private final long generationComplexityMs;
        private final long assemblyComplexityMs;
        private final long verificationComplexityMs;
        private final long shareVerificationComplexityMs;
        private final long aggregateVerificationComplexityMs;
        private final long generationOperationCount;
        private final long shareVerificationOperationCount;
        private final long assemblyOperationCount;
        private final long aggregateVerificationOperationCount;
        private final long individualProofBytes;
        private final long aggregateProofBytes;

        RequestFailedException(
                ErrorType errorType,
                String message,
                int retryCount,
                int nodesContacted,
                int sharesCollected,
                long transferredBytes,
                Throwable cause
        ) {
            this(errorType, message, retryCount, nodesContacted, sharesCollected, transferredBytes, 0, 0, 0, cause);
        }

        RequestFailedException(
                ErrorType errorType,
                String message,
                int retryCount,
                int nodesContacted,
                int sharesCollected,
                long transferredBytes,
                long generationComplexityMs,
                long assemblyComplexityMs,
                long verificationComplexityMs,
                Throwable cause
        ) {
            this(
                    errorType,
                    message,
                    retryCount,
                    nodesContacted,
                    sharesCollected,
                    transferredBytes,
                    generationComplexityMs,
                    assemblyComplexityMs,
                    verificationComplexityMs,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    cause
            );
        }

        RequestFailedException(
                ErrorType errorType,
                String message,
                int retryCount,
                int nodesContacted,
                int sharesCollected,
                long transferredBytes,
                long generationComplexityMs,
                long assemblyComplexityMs,
                long verificationComplexityMs,
                long shareVerificationComplexityMs,
                long aggregateVerificationComplexityMs,
                long generationOperationCount,
                long shareVerificationOperationCount,
                long assemblyOperationCount,
                long aggregateVerificationOperationCount,
                long individualProofBytes,
                long aggregateProofBytes,
                Throwable cause
        ) {
            super(errorType, message, cause);
            this.retryCount = Math.max(0, retryCount);
            this.nodesContacted = Math.max(0, nodesContacted);
            this.sharesCollected = Math.max(0, sharesCollected);
            this.transferredBytes = Math.max(0, transferredBytes);
            this.generationComplexityMs = Math.max(0, generationComplexityMs);
            this.assemblyComplexityMs = Math.max(0, assemblyComplexityMs);
            this.verificationComplexityMs = Math.max(0, verificationComplexityMs);
            this.shareVerificationComplexityMs = Math.max(0, shareVerificationComplexityMs);
            this.aggregateVerificationComplexityMs = Math.max(0, aggregateVerificationComplexityMs);
            this.generationOperationCount = Math.max(0, generationOperationCount);
            this.shareVerificationOperationCount = Math.max(0, shareVerificationOperationCount);
            this.assemblyOperationCount = Math.max(0, assemblyOperationCount);
            this.aggregateVerificationOperationCount = Math.max(0, aggregateVerificationOperationCount);
            this.individualProofBytes = Math.max(0, individualProofBytes);
            this.aggregateProofBytes = Math.max(0, aggregateProofBytes);
        }

        int retryCount() {
            return retryCount;
        }

        int nodesContacted() {
            return nodesContacted;
        }

        int sharesCollected() {
            return sharesCollected;
        }

        long transferredBytes() {
            return transferredBytes;
        }

        long generationComplexityMs() {
            return generationComplexityMs;
        }

        long assemblyComplexityMs() {
            return assemblyComplexityMs;
        }

        long verificationComplexityMs() {
            return verificationComplexityMs;
        }

        long shareVerificationComplexityMs() {
            return shareVerificationComplexityMs;
        }

        long aggregateVerificationComplexityMs() {
            return aggregateVerificationComplexityMs;
        }

        long generationOperationCount() {
            return generationOperationCount;
        }

        long shareVerificationOperationCount() {
            return shareVerificationOperationCount;
        }

        long assemblyOperationCount() {
            return assemblyOperationCount;
        }

        long aggregateVerificationOperationCount() {
            return aggregateVerificationOperationCount;
        }

        long individualProofBytes() {
            return individualProofBytes;
        }

        long aggregateProofBytes() {
            return aggregateProofBytes;
        }

        PreviousCost toPreviousCostReplacingGeneration(long generationComplexityMs, long generationOperationCount) {
            return new PreviousCost(
                    generationComplexityMs,
                    assemblyComplexityMs,
                    verificationComplexityMs,
                    shareVerificationComplexityMs,
                    aggregateVerificationComplexityMs,
                    generationOperationCount,
                    shareVerificationOperationCount,
                    assemblyOperationCount,
                    aggregateVerificationOperationCount,
                    individualProofBytes,
                    aggregateProofBytes
            );
        }
    }
}
