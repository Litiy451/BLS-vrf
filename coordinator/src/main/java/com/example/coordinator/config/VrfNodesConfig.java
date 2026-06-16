package com.example.coordinator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Arrays;
import java.util.List;

@ConfigurationProperties(prefix = "coordinator")
public record VrfNodesConfig(
        String vrfNodes,
        String schemeName,
        int threshold,
        int httpTimeoutMs,
        long requestDelayMs,
        long requestJitterMs,
        long networkDelayMs,
        long networkJitterMs,
        long perNodeOverheadMs,
        long hashToCurveCostMs,
        long scalarMultiplicationCostMs,
        long pairingCostMs,
        long g1AddCostMs,
        long interpolationCostMs,
        String verificationStrategy,
        double retryFailureProbability
) {

    public List<String> nodeUrls() {
        return Arrays.stream(vrfNodes.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
