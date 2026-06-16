package com.example.coordinator.service;

import com.example.coordinator.config.VrfNodesConfig;
import com.example.coordinator.dto.NodeVrfResponse;
import com.example.coordinator.model.VerificationStrategy;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;

@Service
public class ProofVerificationService {

    public static final int SHARE_SIZE_BYTES = 48;
    public static final int AGGREGATE_PROOF_SIZE_BYTES = 48;
    public static final int RANDOM_VALUE_SIZE_BYTES = 32;

    private final VrfNodesConfig config;

    public ProofVerificationService(VrfNodesConfig config) {
        this.config = config;
    }

    public List<NodeVrfResponse> validShares(String input, List<NodeVrfResponse> candidates) {
        return candidates.stream()
                .filter(response -> isShareConsistent(input, response))
                .sorted(Comparator.comparing(NodeVrfResponse::nodeId))
                .toList();
    }

    public boolean isShareConsistent(String input, NodeVrfResponse response) {
        if (response == null || response.nodeId() == null || response.share() == null || response.proof() == null) {
            return false;
        }
        if (response.publicKey() == null || response.publicKey().isBlank()) {
            return false;
        }
        if (!config.schemeName().equals(response.scheme())) {
            return false;
        }
        return verifySignature(input, response) && expectedShare(input, response).equals(response.share());
    }

    public AssemblyResult assemble(String input, List<NodeVrfResponse> candidates, int threshold, VerificationStrategy strategy) {
        return switch (strategy) {
            case INDIVIDUAL -> assembleWithShareVerification(input, candidates, threshold, false);
            case COMPARE -> assembleWithShareVerification(input, candidates, threshold, true);
            case AGGREGATE -> assembleWithAggregateVerification(input, candidates, threshold);
        };
    }

    private AssemblyResult assembleWithShareVerification(
            String input,
            List<NodeVrfResponse> candidates,
            int threshold,
            boolean verifyAggregate
    ) {
        List<NodeVrfResponse> validShares = validShares(input, candidates);
        if (validShares.size() < threshold) {
            return AssemblyResult.failed(validShares, candidates.size() - validShares.size(), candidates.size(), 0);
        }

        List<NodeVrfResponse> selectedShares = validShares.stream()
                .limit(threshold)
                .toList();
        AssemblyResult assembled = assembled(input, selectedShares, candidates.size(), verifyAggregate ? 1 : 0);
        if (verifyAggregate && !isAggregateValid(input, assembled)) {
            return AssemblyResult.failed(selectedShares, 0, candidates.size(), 1);
        }
        return assembled;
    }

    private AssemblyResult assembleWithAggregateVerification(String input, List<NodeVrfResponse> candidates, int threshold) {
        List<List<NodeVrfResponse>> combinations = thresholdCombinations(candidates, threshold);
        int attempts = 0;
        for (List<NodeVrfResponse> combination : combinations) {
            attempts++;
            AssemblyResult assembled = assembled(input, combination, 0, attempts);
            if (isAggregateValid(input, assembled)) {
                return assembled;
            }
        }

        List<NodeVrfResponse> selected = candidates.stream()
                .limit(Math.min(threshold, candidates.size()))
                .toList();
        return AssemblyResult.failed(selected, Math.max(0, threshold - selected.size()), 0, attempts);
    }

    public boolean isAggregateValid(String input, AssemblyResult result) {
        if (!result.success()) {
            return false;
        }
        String expectedProof = aggregateProof(input, result.selectedShares());
        String expectedValue = randomValue(expectedProof);
        boolean signaturesValid = result.selectedShares().stream()
                .allMatch(response -> isShareConsistent(input, response));
        return signaturesValid && expectedProof.equals(result.aggregateProof()) && expectedValue.equals(result.vrfValue());
    }

    private AssemblyResult assembled(
            String input,
            List<NodeVrfResponse> selectedShares,
            int shareVerificationCount,
            int aggregateVerificationCount
    ) {
        String aggregateProof = aggregateProof(input, selectedShares);
        String vrfValue = randomValue(aggregateProof);
        long transferredBytes = selectedShares.stream()
                .mapToLong(NodeVrfResponse::responseSizeBytes)
                .sum() + AGGREGATE_PROOF_SIZE_BYTES + RANDOM_VALUE_SIZE_BYTES;

        return AssemblyResult.success(
                vrfValue,
                aggregateProof,
                selectedShares.stream()
                        .sorted(Comparator.comparing(NodeVrfResponse::nodeId))
                        .toList(),
                transferredBytes,
                shareVerificationCount,
                aggregateVerificationCount
        );
    }

    private boolean verifySignature(String input, NodeVrfResponse response) {
        try {
            byte[] publicKey = HexFormat.of().parseHex(response.publicKey());
            byte[] proof = HexFormat.of().parseHex(response.proof());
            KeyFactory keyFactory = KeyFactory.getInstance("Ed25519");
            Signature signature = Signature.getInstance("Ed25519");
            signature.initVerify(keyFactory.generatePublic(new X509EncodedKeySpec(publicKey)));
            update(signature, "threshold-bls-vrf-share-signature");
            update(signature, config.schemeName());
            update(signature, response.nodeId());
            update(signature, input);
            return signature.verify(proof);
        } catch (Exception e) {
            return false;
        }
    }

    private String expectedShare(String input, NodeVrfResponse response) {
        return hashHex(
                "threshold-bls-vrf-share",
                SHARE_SIZE_BYTES,
                config.schemeName(),
                response.nodeId(),
                input,
                response.proof()
        );
    }

    private String aggregateProof(String input, List<NodeVrfResponse> shares) {
        String material = shares.stream()
                .sorted(Comparator.comparing(NodeVrfResponse::nodeId))
                .map(NodeVrfResponse::share)
                .reduce("", (left, right) -> left + right);
        return hashHex("threshold-bls-vrf-aggregate", AGGREGATE_PROOF_SIZE_BYTES, config.schemeName(), input, material);
    }

    private String randomValue(String aggregateProof) {
        return hashHex("threshold-bls-vrf-output", RANDOM_VALUE_SIZE_BYTES, config.schemeName(), aggregateProof, "");
    }

    private List<List<NodeVrfResponse>> thresholdCombinations(List<NodeVrfResponse> candidates, int threshold) {
        List<NodeVrfResponse> ordered = candidates.stream()
                .sorted(Comparator.comparing(NodeVrfResponse::nodeId))
                .toList();
        List<List<NodeVrfResponse>> result = new ArrayList<>();
        collectCombinations(ordered, threshold, 0, new ArrayList<>(), result);
        return result;
    }

    private void collectCombinations(
            List<NodeVrfResponse> candidates,
            int threshold,
            int index,
            List<NodeVrfResponse> current,
            List<List<NodeVrfResponse>> result
    ) {
        if (current.size() == threshold) {
            result.add(List.copyOf(current));
            return;
        }
        for (int i = index; i < candidates.size(); i++) {
            current.add(candidates.get(i));
            collectCombinations(candidates, threshold, i + 1, current, result);
            current.remove(current.size() - 1);
        }
    }

    private String hashHex(String domain, int bytes, String... values) {
        try {
            byte[] expanded = new byte[bytes];
            int offset = 0;
            int counter = 0;
            while (offset < bytes) {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                digest.update((byte) counter++);
                update(digest, domain);
                for (String value : values) {
                    update(digest, value);
                }
                byte[] block = digest.digest();
                int length = Math.min(block.length, bytes - offset);
                System.arraycopy(block, 0, expanded, offset, length);
                offset += length;
            }
            return HexFormat.of().formatHex(expanded);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to evaluate threshold BLS VRF model", e);
        }
    }

    private void update(MessageDigest digest, String value) {
        digest.update(value.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
    }

    private void update(Signature signature, String value) throws Exception {
        signature.update(value.getBytes(StandardCharsets.UTF_8));
        signature.update((byte) 0);
    }

    public record AssemblyResult(
            boolean success,
            String vrfValue,
            String aggregateProof,
            List<NodeVrfResponse> selectedShares,
            long transferredBytes,
            int invalidShares,
            int shareVerificationCount,
            int aggregateVerificationCount
    ) {
        static AssemblyResult success(
                String vrfValue,
                String aggregateProof,
                List<NodeVrfResponse> selectedShares,
                long transferredBytes,
                int shareVerificationCount,
                int aggregateVerificationCount
        ) {
            return new AssemblyResult(
                    true,
                    vrfValue,
                    aggregateProof,
                    selectedShares,
                    transferredBytes,
                    0,
                    Math.max(0, shareVerificationCount),
                    Math.max(0, aggregateVerificationCount)
            );
        }

        static AssemblyResult failed(
                List<NodeVrfResponse> selectedShares,
                int invalidShares,
                int shareVerificationCount,
                int aggregateVerificationCount
        ) {
            return new AssemblyResult(
                    false,
                    null,
                    null,
                    selectedShares,
                    0,
                    Math.max(0, invalidShares),
                    Math.max(0, shareVerificationCount),
                    Math.max(0, aggregateVerificationCount)
            );
        }
    }
}
