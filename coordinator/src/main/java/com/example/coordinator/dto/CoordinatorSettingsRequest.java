package com.example.coordinator.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;

public record CoordinatorSettingsRequest(
        @Min(1) int threshold,
        @Min(0) long requestDelayMs,
        @Min(0) long requestJitterMs,
        @Min(0) long networkDelayMs,
        @Min(0) long networkJitterMs,
        @Min(0) long perNodeOverheadMs,
        @Min(0) long hashToCurveCostMs,
        @Min(0) long scalarMultiplicationCostMs,
        @Min(0) long pairingCostMs,
        @Min(0) long g1AddCostMs,
        @Min(0) long interpolationCostMs,
        String verificationStrategy,
        @DecimalMin("0.0") @DecimalMax("1.0") double retryFailureProbability
) {
}
