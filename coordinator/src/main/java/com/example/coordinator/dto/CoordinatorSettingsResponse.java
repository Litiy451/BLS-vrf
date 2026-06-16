package com.example.coordinator.dto;

public record CoordinatorSettingsResponse(
        int threshold,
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
}
